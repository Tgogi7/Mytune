# Tu Debian como servidor de Mytune — la guía completa (versión Cloudflare)

> **Qué consigues con esto.** Un solo enlace `https://musica.tudominio.com` y
> un token, que hacen tres cosas:
>
> 1. **La música pasa por tu Debian.** La app ya no pide el audio a YouTube
>    desde tu teléfono: se lo pide a tu Debian, tu Debian lo descarga y te lo
>    reenvía. Ni tu IP ni tu VPN están en el camino: YouTube ve la IP de tu
>    casa, no la del teléfono, y una VPN que bloquee el audio deja de
>    importar. No ahorra datos móviles (al celular llegan los mismos bytes),
>    lo que ahorra es la jam (ver el punto 2).
> 2. **La jam pasa por tu Debian** en vez de por los relays públicos: una sola
>    conexión en lugar de doce (menos batería), sin límites ni baneos ajenos,
>    y con eso desaparece el "se perdió el contacto con el anfitrión".
> 3. **Los stickers y GIFs** de la jam se suben a tu servidor.
>
> **Cómo decide la app qué usar.** Solo manda el anfitrión. Si el anfitrión
> tiene encendido "La jam por tu túnel", la sala va por tu Debian y los
> invitados lo siguen solos; si lo tiene apagado, la sala va por los relays
> públicos y los invitados lo siguen igual. Nunca están los dos activos a la
> vez: es justo lo que evita gastar batería. El interruptor del invitado solo
> dice dónde mirar primero.
>
> **Lo que tienes que preparar antes de empezar:** un dominio gestionado en
> Cloudflare (gratis; puede ser el que ya tienes, apuntando sus DNS a
> Cloudflare) y tu Debian con acceso a internet, sin abrir ningún puerto.

Todo lo que la guía usa está también en `services/mytune-server/` del
proyecto: `proxy.py`, `mytune-proxy.service`, `Caddyfile` y `subir.php`.

## El mapa

```
Internet ──HTTPS──> Cloudflare ──túnel──> cloudflared (tu Debian)
                                             │
                                             ▼ http://127.0.0.1:8080
                                          Caddy, que reparte:
                                            /api/stream/<id>  → proxy.py        (puerto 8000)
                                            /relay            → nostr-rs-relay  (puerto 8081)
                                            /subir.php, /i/   → subir.php (php-fpm, /var/www/subida)
```

Ningún puerto queda abierto hacia internet: cloudflared sale de tu Debian hacia
Cloudflare y mantiene el túnel abierto él solo.

---

## Paso 1 — Lo básico

```bash
sudo apt update
sudo apt install -y curl ca-certificates debian-keyring debian-archive-keyring \
  caddy php-fpm docker.io python3-venv openssl
```

`caddy` desde los repositorios de Debian sirve (es la 2.x). Si `apt` no lo
encuentra, instala el oficial:

```bash
curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/gpg.key' | sudo gpg --dearmor -o /usr/share/keyrings/caddy-stable-archive-keyring.gpg
curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/debian.deb.txt' | sudo tee /etc/apt/sources.list.d/caddy-stable.list
sudo apt update && sudo apt install -y caddy
```

Comprueba la versión: `caddy version` debe decir `v2.` algo.

## Paso 2 — El token (la llave de todo)

Un token es una palabra larga imposible de adivinar. La app la manda en cada
petición (en la dirección) y el servidor solo responde a quien la trae. La
usan el proxy de música y el relay de la jam; es **la misma** para los dos.

```bash
openssl rand -hex 24
```

Copia el resultado (48 caracteres). Guárdalo: lo pondrás en el servidor y en
la app. En esta guía se escribe `EL_TOKEN_SECRETO` donde va el tuyo.

## Paso 3 — El proxy de música

Es un script pequeño que hace dos cosas: pregunta a `yt-dlp` por la dirección
del audio de una canción, y luego reenvía los bytes al que los pidió.

**3.1. Un entorno propio para `yt-dlp`** (así no choca con el Python del sistema):

```bash
sudo mkdir -p /opt/mytune
sudo python3 -m venv /opt/mytune/venv
sudo /opt/mytune/venv/bin/pip install -U yt-dlp
```

Comprueba que resuelve (tarda unos segundos):

```bash
/opt/mytune/venv/bin/yt-dlp -f 140 -g -- https://www.youtube.com/watch?v=dQw4w9WgXcQ
```

Debe imprimir una dirección `https://…googlevideo.com…`. Si dice que el
video no está disponible, está bien igual: lo importante es que `yt-dlp`
contesta.

**3.2. El script.** Crea `/opt/mytune/proxy.py` con este contenido exacto
(es el `services/mytune-server/proxy.py` del proyecto):

```python
    #!/usr/bin/env python3
    """
    Mytune's music proxy: the app asks for a song's audio here, the server fetches
    it and hands the bytes on, so the phone's address never touches YouTube and
    no VPN in between matters. Same link and token as the jam's relay
    (see SERVIDOR-DEBIAN.md).

        GET /api/stream/<videoId>?q=low|med|high&token=<secret>

    Only Python's standard library plus yt-dlp, which does the resolving.
    """
    import hmac
    import os
    import re
    import subprocess
    import time
    import urllib.error
    import urllib.request
    from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

    TOKEN = os.environ.get("MYTUNE_TOKEN", "").strip()
    PORT = int(os.environ.get("MYTUNE_PORT", "8000"))
    # What each quality asks yt-dlp for: one audio format, the best of its size.
    FORMATS = {
        "low": "139/bestaudio[abr<=64]/worstaudio",
        "med": "140/bestaudio[abr<=128]/bestaudio",
        "high": "251/bestaudio",
    }
    TYPES = {"m4a": "audio/mp4", "webm": "audio/webm", "mp3": "audio/mpeg", "ogg": "audio/ogg"}
    VIDEO_ID = re.compile(r"^[A-Za-z0-9_-]{11}$")
    # A resolved address goes stale after a few minutes; keep it a little less than that.
    KEEP_SECONDS = 8 * 60
    cache = {}


    def resolve(video_id, quality):
        key = (video_id, quality)
        hit = cache.get(key)
        if hit and hit[2] > time.time():
            return hit
        cmd = [
            "yt-dlp", "-f", FORMATS.get(quality, FORMATS["med"]), "-g",
            "--no-warnings", "--no-playlist", "--no-progress", "--",
            "https://www.youtube.com/watch?v=" + video_id,
        ]
        done = subprocess.run(cmd, capture_output=True, text=True, timeout=60)
        lines = [l.strip() for l in done.stdout.splitlines() if l.strip().startswith("http")]
        if not lines:
            raise LookupError(done.stderr.strip()[-300:] or "yt-dlp gave no address")
        # One audio format prints one address; a combined one prints two, the audio last.
        url = lines[-1]
        low = url.lower()
        ext = "webm" if ("audio/webm" in low or "%2fwebm" in low or "opus" in low) else "m4a"
        hit = (url, ext, time.time() + KEEP_SECONDS)
        if len(cache) > 500:
            cache.clear()
        cache[key] = hit
        return hit


    class Handler(BaseHTTPRequestHandler):
        server_version = "mytune-proxy/1.0"

        def log_message(self, fmt, *args):
            if os.environ.get("MYTUNE_QUIET") != "1":
                super().log_message(fmt, *args)

        def _text(self, code, body):
            data = body.encode("utf-8")
            self.send_response(code)
            self.send_header("Content-Type", "text/plain; charset=utf-8")
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            if self.command != "HEAD":
                self.wfile.write(data)

        def do_HEAD(self):
            self.do_GET()

        def do_GET(self):
            parts = self.path.split("?", 1)
            path = parts[0].strip("/")
            query = parts[1] if len(parts) > 1 else ""
            params = dict(p.split("=", 1) for p in query.split("&") if "=" in p)
            if not TOKEN or not hmac.compare_digest(params.get("token", ""), TOKEN):
                return self._text(403, "forbidden")
            bits = path.split("/")
            if len(bits) != 3 or bits[0] != "api" or bits[1] != "stream" or not VIDEO_ID.match(bits[2]):
                return self._text(404, "not found")
            video_id = bits[2]
            quality = params.get("q", "med")
            try:
                url, ext, _ = resolve(video_id, quality)
            except LookupError as e:
                return self._text(404, "couldn't resolve: " + str(e))
            except Exception as e:
                return self._text(502, "resolver failed: " + type(e).__name__)
            request = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
            range_header = self.headers.get("Range")
            if range_header:
                request.add_header("Range", range_header)
            try:
                upstream = urllib.request.urlopen(request, timeout=30)
            except urllib.error.HTTPError as e:
                if e.code != 416:
                    cache.pop((video_id, quality), None)
                return self._text(e.code if e.code == 416 else 502, "upstream said " + str(e.code))
            except Exception as e:
                cache.pop((video_id, quality), None)
                return self._text(502, "upstream failed: " + type(e).__name__)
            with upstream:
                self.send_response(upstream.status)
                self.send_header("Content-Type", TYPES.get(ext, "application/octet-stream"))
                for name in ("Content-Length", "Content-Range", "Accept-Ranges", "Last-Modified"):
                    value = upstream.headers.get(name)
                    if value:
                        self.send_header(name, value)
                self.end_headers()
                if self.command == "HEAD":
                    return
                try:
                    while True:
                        chunk = upstream.read(64 * 1024)
                        if not chunk:
                            break
                        self.wfile.write(chunk)
                except (BrokenPipeError, ConnectionResetError):
                    pass


    if __name__ == "__main__":
        if not TOKEN:
            raise SystemExit("MYTUNE_TOKEN is not set: the proxy refuses to run without a token")
        ThreadingHTTPServer(("127.0.0.1", PORT), Handler).serve_forever()
```

**3.3. Que arranque solo.** Crea `/etc/systemd/system/mytune-proxy.service`:

```ini
    [Unit]
    Description=Mytune music proxy (the app's songs go through this server)
    After=network-online.target
    Wants=network-online.target

    [Service]
    User=www-data
    Environment=MYTUNE_TOKEN=PON_AQUI_EL_TOKEN
    Environment=MYTUNE_PORT=8000
    Environment=MYTUNE_QUIET=1
    ExecStart=/opt/mytune/venv/bin/python /opt/mytune/proxy.py
    Restart=always
    RestartSec=5

    [Install]
    WantedBy=multi-user.target
```

Cambia `PON_AQUI_EL_TOKEN` por el token del paso 2 (solo lo que va después de
`MYTUNE_TOKEN=`). Luego:

```bash
sudo chown -R www-data:www-data /opt/mytune
sudo systemctl daemon-reload
sudo systemctl enable --now mytune-proxy
```

**3.4. Probarlo en local** (cambia el token por el tuyo):

```bash
curl -s -o /dev/null -w "%{http_code} %{content_type} %{size_download}\n" \
  "http://127.0.0.1:8000/api/stream/dQw4w9WgXcQ?q=low&token=EL_TOKEN_SECRETO"
```

Tiene que decir `200 audio/mp4` y un tamaño de varios megabytes. Un `403`
es el token mal escrito; un `404` es que `yt-dlp` no pudo resolver (mira
`sudo journalctl -u mytune-proxy -n 30`).

## Paso 4 — El relay de la jam

Es el servidor por el que pasan los mensajes de la sala. Los mensajes viajan
cifrados de extremo a extremo: el relay solo los reparte, no puede leerlos.
Los de la sala son efímeros (no se guardan), así que no crece.

```bash
sudo docker run -d --name nostr-relay --restart unless-stopped \
  -p 127.0.0.1:8081:8080 \
  -v /opt/mytune/relay:/usr/src/app/data \
  scsibug/nostr-rs-relay:latest
sudo chown -R www-data:www-data /opt/mytune/relay
```

Ojo al `-p 127.0.0.1:8081:8080`: el relay escucha en su propio puerto 8080
dentro del contenedor, y aquí se publica **solo en local** como 8081. Así
nadie desde internet llega a él sin pasar por Caddy y su token.

Comprueba que contesta (debe decir `101 Switching Protocols` o quedarse
esperando; con `curl -i -N` verás las cabeceras):

```bash
curl -i -N --max-time 3 -H "Connection: Upgrade" -H "Upgrade: websocket" \
  -H "Sec-WebSocket-Version: 13" -H "Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==" \
  http://127.0.0.1:8081
```

Si prefieres no usar Docker, el proyecto se compila desde el código con Rust
(`https://github.com/scsibug/nostr-rs-relay`); el binario escucha en el 8080 y
se configura igual: publícalo en local como 8081.

## Paso 5 — Las subidas de stickers y GIFs

```bash
sudo mkdir -p /var/www/subida/i
```

Crea `/var/www/subida/subir.php` con el `services/mytune-server/subir.php`
del proyecto (es el mismo de siempre con el dominio cambiado). **Cambia
`musica.tudominio.com` dentro del archivo por tu dominio.** Luego:

```bash
sudo chown -R www-data:www-data /var/www/subida
```

Y que no se acumulen para siempre (borra los de más de 60 días, cada día a las 4):

```bash
echo "0 4 * * * find /var/www/subida/i -type f -mtime +60 -delete" | sudo crontab -
```

## Paso 6 — Caddy reparte

Caddy recibe todo lo que trae el túnel y lo manda al sitio que toca. Reemplaza
**todo** el contenido de `/etc/caddy/Caddyfile` por el
`services/mytune-server/Caddyfile` del proyecto:

```caddyfile
    # Mytune's server, behind cloudflared (which answers on the Internet with HTTPS
    # and hands everything to this file on 127.0.0.1:8080). One hostname, three things:
    #   /api/stream/<id>   the music proxy        (proxy.py,       127.0.0.1:8000)
    #   /relay             the jam's own relay    (nostr-rs-relay, 127.0.0.1:8081)
    #   /subir.php, /i/    the stickers and GIFs  (php-fpm,        /var/www/subida)
    #
    # Change EL_TOKEN_SECRETO below to the token you generated (step 2 of the guide).
    {
    	auto_https off
    }

    :8080 {
    	encode zstd gzip

    	# The jam's relay: only the house's token opens it. The app connects to
    	# wss://…/relay?token=… (see Together.tunnelRelay), so the token is in the
    	# address and can be checked here before the relay is reached.
    	@relay path /relay
    	handle @relay {
    		@wrongToken not query token=EL_TOKEN_SECRETO
    		respond @wrongToken 403
    		reverse_proxy 127.0.0.1:8081
    	}

    	# The music proxy: it checks the token itself (proxy.py).
    	handle /api/stream/* {
    		reverse_proxy 127.0.0.1:8000
    	}

    	# Stickers and GIFs (see subir.php): the upload and the pictures, open to
    	# whoever has the picture's unguessable name, as with any public host.
    	handle /subir.php {
    		root * /var/www/subida
    		php_fastcgi unix//run/php/php-fpm.sock
    	}
    	handle /i/* {
    		root * /var/www/subida
    		file_server
    	}

    	# Anything else: nothing.
    	handle {
    		respond 404
    	}
    }
```

Cambia `EL_TOKEN_SECRETO` (la línea `@wrongToken`) por tu token. No hay que
tocar nada más: este Caddy no usa HTTPS porque Cloudflare ya lo pone.

```bash
sudo systemctl reload caddy
```

Prueba el conjunto en local:

```bash
# el proxy, a través de Caddy (200 audio/mp4)
curl -s -o /dev/null -w "%{http_code}\n" "http://127.0.0.1:8080/api/stream/dQw4w9WgXcQ?q=low&token=EL_TOKEN_SECRETO"
# el relay sin token (403) y con el token (101 o se queda esperando)
curl -s -o /dev/null -w "%{http_code}\n" --max-time 3 "http://127.0.0.1:8080/relay"
curl -s -o /dev/null -w "%{http_code}\n" --max-time 3 -H "Connection: Upgrade" -H "Upgrade: websocket" \
  -H "Sec-WebSocket-Version: 13" -H "Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==" "http://127.0.0.1:8080/relay?token=EL_TOKEN_SECRETO"
```

## Paso 7 — Cloudflare Tunnel

**7.1. El dominio en Cloudflare.** En `https://dash.cloudflare.com` añade tu
dominio (plan gratis) y, en tu registrador, cambia los servidores DNS por los
que Cloudflare te indique. Espera a que diga "Active" (de minutos a unas horas).

**7.2. Instalar cloudflared:**

```bash
wget -O /tmp/cloudflared.deb https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-linux-amd64.deb
sudo dpkg -i /tmp/cloudflared.deb && rm /tmp/cloudflared.deb
cloudflared --version
```

**7.3. Crear el túnel.** En el panel de Cloudflare: **Zero Trust → Networks →
Tunnels → Create a tunnel → Cloudflared**, ponle el nombre `mytune`, y copia
el **token del túnel** que te muestra (es otro token, distinto del del paso 2:
este identifica tu servidor ante Cloudflare). Instala el servicio con él:

```bash
sudo cloudflared service install EL_TOKEN_DEL_TUNEL
sudo systemctl enable --now cloudflared
sudo systemctl status cloudflared --no-pager | head -5
```

**7.4. Publicar la dirección.** En el mismo túnel, pestaña **Public Hostname →
Add a public hostname**, y pon exactamente:

| Campo | Valor |
| --- | --- |
| Subdomain | `musica` |
| Domain | `tudominio.com` (el tuyo) |
| Type | `HTTP` |
| URL | `127.0.0.1:8080` |

Con eso `https://musica.tudominio.com` existe y llega a tu Caddy.

**7.5. Probar desde fuera** (con los datos móviles del celular, no con tu Wi-Fi):

```bash
curl -s -o /dev/null -w "%{http_code} %{content_type}\n" \
  "https://musica.tudominio.com/api/stream/dQw4w9WgXcQ?q=low&token=EL_TOKEN_SECRETO"
```

`200 audio/mp4`: todo el camino funciona. Si da `502` o `530`, el túnel no
llega al 8080: revisa `sudo journalctl -u cloudflared -n 30` y que Caddy esté
en marcha (`sudo systemctl status caddy`).

## Paso 8 — En la app

**Música** (cualquier dispositivo, anfitrión o invitado):

- Ajustes → **Music proxy** (en el celular: el diálogo del proxy de audio).
- Server address: `https://musica.tudominio.com`
- Token: el del paso 2.
- Quality: `med` para empezar (128 kbps); `low` gasta menos datos, `high`
  suena mejor y gasta más.

**La jam** (solo en el anfitrión importa): Ajustes → Listen together →
**"The jam by your tunnel"** encendido (celular: la tarjeta junto a "Un
servidor tuyo"; PC: al final de "Music proxy"). La app arma sola la
dirección del relay: `wss://musica.tudominio.com/relay?token=…`, con la misma
dirección y el mismo token. No hay que escribir nada más.

**Los invitados:** cada uno con su música configurada igual (dirección y
token). El interruptor del túnel da igual en ellos: la app mira primero donde
el invitado tenga configurado y, si ahí no hay anfitrión, prueba el otro
camino a los 12 segundos y se queda donde el anfitrión esté. En el log de la
jam se lee: `the room travels by the house's tunnel` o `…by the public
relays`, y si cambió de camino, `no host where this phone looked…`.

**Los stickers:** Ajustes → "Un servidor tuyo" → `https://musica.tudominio.com/subir.php`.

## Qué comprobar cuando algo no va

| Síntoma | Dónde mirar |
| --- | --- |
| La música no arranca con el proxy puesto | `sudo journalctl -u mytune-proxy -n 30`; prueba el `curl` del paso 3.4 en el servidor |
| `403` en el curl | el token no coincide entre la app y el servidor (paso 2 en `mytune-proxy.service` y en el `Caddyfile`) |
| La jam dice que no encuentra al anfitrión con el túnel | el `curl` del relay del paso 6; `sudo docker logs nostr-relay` |
| Todo da `502`/`530` desde fuera | `sudo journalctl -u cloudflared -n 30`; el Public Hostname debe apuntar a `http://127.0.0.1:8080` |
| Un sticker no sube | que `subir.php` tenga tu dominio y que `php-fpm` esté activo: `sudo systemctl status php*-fpm` |

## Seguridad, sin adornos

- El token es la llave: quien lo tenga puede usar tu proxy y tu relay. No lo
  publiques; pásalo solo a quien invites.
- Nada de la sala se guarda en tu servidor: los mensajes son cifrados y
  efímeros; el relay no puede leerlos ni los conserva.
- El proxy solo acepta identificadores de video de YouTube (11 caracteres) y
  solo entrega audio: no es un proxy de propósito general.
- Mantén `yt-dlp` al día, porque YouTube cambia: una vez al mes,
  `sudo /opt/mytune/venv/bin/pip install -U yt-dlp && sudo systemctl restart mytune-proxy`.

## Lo que cambia respecto a la guía anterior

- Ya no hacen falta DuckDNS ni abrir el puerto 443 ni los certificados de
  Caddy: Cloudflare pone el HTTPS y el túnel entra solo.
- Ya no existe el ajuste "Un relay propio": la jam usa la misma dirección y
  el mismo token que el proxy de música, con un solo interruptor.
