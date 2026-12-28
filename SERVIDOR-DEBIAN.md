# Tu Debian como servidor de la jam — la guía completa

> **Veredicto primero, con el agua clara:**
>
> El **chat y la jam se quedan donde están** (los relays de Nostr). Funcionan
> sin servidor, cifrados de extremo a extremo, y no hay nada tuyo expuesto
> a mantener. Mover TODO el chat a tu Debian sería cambiar algo que ya
> funciona por un punto único de falla: tu PC apagado = jam y chat muertos,
> tu IP cambia = hay que avisarle a la app, tu subida de 4 MB/s compartida
> con todo lo demás de la casa.
>
> Lo que SÍ conviene: **tu Debian como almacén de stickers/GIFs**. Hoy las
> imágenes pesadas se suben a catbox/envs.sh (públicos, a veces bloqueados
> por algunas redes — ya lo viste con el HTTP 412 de catbox). Con tu
> servidor, cada sticker viaja por TU cable: sin límites ajenos, sin baneos,
> y con tus ~4 MB/s de subida sobra para stickers de 500 KB (alrededor de
> un segundo por sticker).
>
> La app ya lo soporta: **Ajustes → "Un servidor tuyo"** — pones la
> dirección de tu servidor y ya. Si está caído, cae al público sin que
> nadie note nada.

## Qué hace falta

- Tu Debian con los puertos 80 y 443 ya abiertos (los tienes) y acceso SSH.
- Un dominio o subdominio apuntando a tu casa (DDNS si tu IP cambia).
- 15 minutos.

El servidor que instalaremos es **Caddy** (el HTTPS sale solo, gratis, sin
renovar certificados a mano) más un mini-script de PHP que guarda el
archivo y responde con su enlace. El contrato es el mismo que usan
0x0.st y envs.sh: un `POST` con el archivo en el campo `file`, y como
respuesta **el enlace completo** en texto plano.

## Paso 1 — El dominio que te encuentra

Si tu IP es fija, salta al paso 2. Si cambia (lo normal):

1. Crea una cuenta gratis en Cloudflare (o DuckDNS, o No-IP).
2. Apunta `casa.tudominio.com` a tu IP pública.
3. En tu Debian, instala el cliente que actualiza la IP sola:

```bash
sudo apt update && sudo apt install -y curl
# DuckDNS (lo más simple; token gratis en duckdns.org):
# pon esto en el cron cada 5 minutos:
echo "*/5 * * * * curl -s 'https://www.duckdns.org/update?domains=TUDOMINIO&token=TUTOKEN&ip=' " | sudo crontab -
```

OJO: si tu proveedor te da **CGNAT** (la IP pública que ves en el router
empieza por 100.64.x.x, o la IP de "cuál es mi IP" no coincide con la del
router), los puertos no llegan a tu casa. En ese caso: IPv6 (los puertos
con IPv6 sí funcionan en muchos CGNAT), o un túnel (cloudflared), o te
quedas con los hosts públicos — la app funciona igual sin tu servidor.

## Paso 2 — Caddy con HTTPS automático

```bash
sudo apt install -y debian-keyring debian-archive-keyring apt-transport-https
curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/gpg.key' | sudo gpg --dearmor -o /usr/share/keyrings/caddy-stable-archive-keyring.gpg
curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/debian.deb.txt' | sudo tee /etc/apt/sources.list.d/caddy-stable.list
sudo apt update && sudo apt install -y caddy php-fpm
```

Crea el sitio, `/etc/caddy/Caddyfile`:

```
casa.tudominio.com {
    root * /var/www/subida
    php_fastcgi unix//run/php/php-fpm.sock
    file_server
    @sologet not path /subir.php
}
```

Y el directorio donde viven los archivos:

```bash
sudo mkdir -p /var/www/subida/i
sudo chown -R www-data:www-data /var/www/subida
```

## Paso 3 — El mini-servidor de subidas

`/var/www/subida/subir.php`:

```php
<?php
// El contrato de la app: archivo en el campo "file", el enlace como
// respuesta, todo el texto y nada más.
$max = 20 * 1024 * 1024; // 20 MB por imagen: más que cualquier sticker
$f = $_FILES['file'] ?? null;
if (!$f || $f['error'] !== UPLOAD_ERR_OK || $f['size'] > $max || !is_uploaded_file($f['tmp_name'])) {
    http_response_code(400); exit;
}
// Solo imágenes, por el nombre que traiga: la app siempre manda sticker.webp o sticker.gif
$ext = strtolower(pathinfo($f['name'], PATHINFO_EXTENSION));
if (!in_array($ext, ['webp', 'gif', 'png', 'jpg', 'jpeg'], true)) {
    http_response_code(400); exit;
}
// Nombre imposible de adivinar (lo mismo que hace 0x0.st).
$nombre = bin2hex(random_bytes(10)) . '.' . $ext;
$mover = '/var/www/subida/i/' . $nombre;
if (!move_uploaded_file($f['tmp_name'], $mover)) { http_response_code(500); exit; }
header('Content-Type: text/plain; charset=utf-8');
echo 'https://casa.tudominio.com/i/' . $nombre;
```

```bash
sudo chown www-data:www-data /var/www/subida/subir.php
sudo systemctl reload caddy
```

## Paso 4 — Que los archivos no se acumulen para siempre

Los stickers viven en mensajes; borrar un archivo viejo rompe ese mensaje
viejo. Una limpieza suave: borrar lo con más de 60 días (el chat de una jam
es de una tarde, no de un archivo).

```bash
echo "0 4 * * * find /var/www/subida/i -type f -mtime +60 -delete" | sudo crontab -
```

## Paso 5 — Probarlo

Desde cualquier red (¡incluida tu casa!):

```bash
curl -F "file=@una-imagen.webp" https://casa.tudominio.com/subir.php
```

Tiene que responder solo el enlace, nada más. Si responde el enlace, en la
app pones en Ajustes → "Un servidor tuyo":

```
https://casa.tudominio.com/subir.php
```

Guardas, y listo: **cada sticker y GIF de la jam sube primero a tu
servidor**. El log de la jam lo dice claramente
(`hosted 524KB on the house's own server`), así lo ves trabajando.

## Paso 6 — Tu propio relay de Nostr (la jam sin límites ajenos)

> **Actualización del 29/12/2026:** el veredicto de arriba ("la jam se queda
> en los relays públicos") cambia a medias. Los públicos **siguen** siendo el
> respaldo, pero ya no conviene que sean lo único: en 16 minutos de sala un
> teléfono recibió 1 260 rechazos ("banned", "blocked", "rate-limited") de
> relays que limitan cuánto se publica, y de 10 relays de la lista solo 4
> respondían de verdad. Eso es lo que hay detrás del "se perdió el contacto
> con el anfitrión".
>
> La solución no es mudar el chat entero a tu servidor (eso sí seguiría siendo
> un punto único de falla), sino **añadir tu servidor como el primer relay**,
> con los públicos de respaldo. Un relay Nostr es un binario pequeño, sin
> base de datos que mantener, que solo pasa mensajes cifrados de un lado a
> otro: no puede leer nada de la sala.

### 1. Instalar el relay (con Docker, lo más simple)

El proyecto se llama **nostr-rs-relay** (https://github.com/scsibug/nostr-rs-relay).
No publica binarios sueltos: la vía cómoda es su imagen de Docker.

```bash
sudo apt install -y docker.io
sudo docker run -d --name nostr-relay --restart unless-stopped \
  -p 127.0.0.1:8080:8080 \
  -v /opt/nostr-relay:/usr/src/app/data \
  scsibug/nostr-rs-relay:latest
```

Con eso escucha en el puerto **8080** de la propia máquina, solo en local
(Caddy lo publica con HTTPS en el paso 3). Los mensajes de la sala son
efímeros (el relay los pasa y no los guarda), así que no crece.

Si prefieres sin Docker, se compila desde el código (tarda unos minutos):

```bash
sudo apt install -y build-essential cmake protobuf-compiler pkg-config libssl-dev curl
curl -sSf https://sh.rustup.rs | sh -s -- -y && source ~/.cargo/env
git clone https://github.com/scsibug/nostr-rs-relay.git && cd nostr-rs-relay
cargo build -q -r
sudo mkdir -p /opt/nostr-relay && sudo cp target/release/nostr-rs-relay /usr/local/bin/
```

Y para que arranque solo, `/etc/systemd/system/nostr-relay.service`:

```
[Unit]
Description=Nostr relay para la jam de Mytune
After=network.target

[Service]
User=www-data
WorkingDirectory=/opt/nostr-relay
ExecStart=/usr/local/bin/nostr-rs-relay
Restart=always
RestartSec=5
LimitNOFILE=4096

[Install]
WantedBy=multi-user.target
```

```bash
sudo systemctl daemon-reload && sudo systemctl enable --now nostr-relay
```

### 2. Ver que está vivo

```bash
curl -i -N -H "Connection: Upgrade" -H "Upgrade: websocket" -H "Sec-WebSocket-Version: 13" -H "Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==" http://127.0.0.1:8080
```

Tiene que responder `101 Switching Protocols` (o quedarse esperando: es un
websocket, eso es buena señal). Un `404` o `connection refused` es que no
arrancó: `sudo docker logs nostr-relay` (o `sudo journalctl -u nostr-relay`)
dice por qué.

### 3. Publicarlo con HTTPS (Caddy)

Añade al `/etc/caddy/Caddyfile` un bloque **aparte** del que ya tienes, con
su propio subdominio (el relay no admite una ruta como `/relay`):

```
relay.tudominio.com {
    reverse_proxy 127.0.0.1:8080
}
```

Crea ese subdominio donde gestionas el dominio (en DuckDNS, `relay` es un
alias que apunta a la misma IP). Luego:

```bash
sudo systemctl reload caddy
```

### 4. Probarlo desde fuera

```bash
# Tiene que responder "101 Switching Protocols" o quedarse esperando (es un websocket)
curl -i -N -H "Connection: Upgrade" -H "Upgrade: websocket" -H "Sec-WebSocket-Version: 13" -H "Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==" https://relay.tudominio.com
```

### 5. En la app

Ajustes → Listen together → **"Un relay propio"** (en el PC, dentro de "Listen
together", al final; en el celular, junto a "Un servidor tuyo"):

```
wss://relay.tudominio.com
```

Guardas. En la **próxima sala** que abras o entres, tu relay va primero: la
app publica por él de preferencia y los públicos quedan de oyentes y
respaldo. Si tu servidor se cae, nadie lo nota: la sala sigue por los
públicos. El log de la jam lo dice (`the house's own relay is …` y luego
`wss://relay.tudominio.com is carrying the room`).

## Seguridad, sin adornos

- El script **solo acepta imágenes** de ≤20 MB y les pone nombres
  aleatorios: nadie puede subir código ni sobreescribir nada.
- Caddy da HTTPS real (Let's Encrypt) — el enlace viaja cifrado.
- Quien tenga un enlace puede ver esa imagen (igual que con catbox o envs);
  los enlaces van DENTRO de mensajes cifrados de la jam, así que solo
  quienes están en la sala los reciben.
- No guardes nada más en ese directorio; es la cara pública de tu casa.
- Si algún día quieres cerrar: borra el dominio de la app (Ajustes) y
  vuelve a los hosts públicos. Los mensajes viejos con enlaces tuyos
  dejarán de cargar esas imágenes — todo lo demás sigue igual.

## Lo que NO haría con ese servidor (por ahora)

- Chat completo: sería reescribir el corazón de la jam por una ganancia
  pequeña (los mensajes de texto ya viajan bien, cifrados, sin dueño).
- Fotos/videos grandes: tu subida de ~4 MB/s lo aguanta para stickers, pero
  un video de 50 MB tardaría ~15 s por cada envío, y el reproductor de
  video en el chat es otra obra. Cuando toque, se hace sobre este mismo
  servidor — la base ya queda puesta.

---

Guía para Mytune · ronda de respuestas, ticks verdaderos y el panel de chat.
