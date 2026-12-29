# Diagnóstico: batería, relays y "se perdió el contacto con el anfitrión"

Ronda del 29 de diciembre de 2026. Lo que sigue sale de leer el log que pasaste
(`mytune-jam-log.txt`, 16 minutos de sala, el celular de anfitrión) junto con el
código, y de probar los relays públicos de verdad: publiqué eventos firmados como
lo hace la app, uno cada 2 s y uno cada 5 s, durante un minuto por relay.

## 1. Lo que el log dice, en números

| Qué | Cuánto en 16 min | Qué significa |
| --- | --- | --- |
| Eventos rechazados por relays | **1 260** | 639 de nostr.oxtr.dev ("blocked"), 627 de relay.damus.io ("rate-limited" y luego "banned"), 94 de relay.nostr.net |
| Intentos de conexión fallidos | 48 | nos.lol, nostr.mom y relay.nostr.band (16 cada uno) no contestan; se reintenta una y otra vez |
| Cortes con "503 Service Unavailable" | 21 | nostr-pub.wellorder.net está saturado |
| Relays que de verdad cargaron la sala | 4 de 10 | primal, snort, nostr.net, offchain |

Por eso la app dice "5 o 6 relays" y nunca el número que esperabas: **de los 10
que había en la lista, 3 están muertos, 1 responde 503, 1 banea y 1 bloquea**.
El contador es honesto; la lista no lo era.

## 2. Por qué se "pierde el contacto con el anfitrión"

El anfitrión publica su estado (canción, posición, cola) **cada 2 segundos, a los
10 relays a la vez**. Eso son 5 eventos por segundo saliendo del teléfono. Los
relays públicos tienen límites por dirección IP, y en tu casa el celular y el PC
salen por la misma IP: cuentan doble. Pasado un momento, damus.io responde
"banned" y oxtr.dev "blocked", y el estado del anfitrión deja de llegar por esos
caminos. El invitado tiene 25 s de tolerancia sin noticias; si en ese rato los
relays que le quedan al anfitrión no coinciden con los que le quedan al
invitado, aparece "Se perdió el contacto con el anfitrión". Es exactamente lo
que describe tu log: el ban de damus ocurre a los **32 segundos** de abrir la sala.

La prueba independiente lo confirma: relay.damus.io acepta **6 eventos** y
después banea, tanto a 2 s como a 5 s de intervalo. No es un problema de ritmo;
es que ese relay no quiere este tráfico.

## 3. Por qué gasta tanta batería (incluso sin jam)

### En la jam (lo que más pesa)

1. **Radio Wi-Fi siempre despierto.** El servicio de la sala toma un
   `WIFI_MODE_FULL_HIGH_PERF`: le prohíbe a la radio ahorrar energía mientras
   dure la sala. Con un mensaje cada 2 s a 10 enchufes, la radio nunca descansa.
2. **Un wake lock parcial** durante toda la sala (necesario para que la música
   siga con la pantalla apagada, pero antes se sumaba a todo lo demás).
3. **El log escribía en la flash una vez por evento.** Cada rechazo de relay
   abría el archivo, escribía una línea y lo cerraba: **1 260 escrituras en 16
   minutos solo por los rechazos**, cada una despierta al teléfono.
4. **Bucles de sondeo**: el anfitrión miraba al reproductor cada 500 ms; el
   invitado se sincronizaba cada 250 ms; el invitado que no veía al anfitrión
   "tocaba la puerta" cada 2 s sin parar (más gasolina al fuego de los límites).
5. **10 websockets** abiertos, cada uno con su ping cada 25 s y sus
   reconexiones.

### Sin jam (de la app original, no lo toqué en esta ronda salvo lo indicado)

- **Connect** (la sincronización entre tus dispositivos) usa los mismos relays
  públicos con un latido cada 1 s cuando tienes sesión iniciada. Ahora se
  beneficia de la lista nueva de relays y del "publicar solo en los sanos", pero
  sigue siendo un consumo permanente mientras esté activo. Si no lo usas,
  apágalo en Ajustes; es el primer sitio donde mirar si el celular baja de
  batería sin hacer nada.
- El reproductor tiene bucles internos de precarga (consultas cada 100 ms
  mientras elige una fuente) y la pantalla del reproductor anima a 60 fps
  (luces ambientales, portada, letra) mientras está abierta. Es el precio de
  esas funciones, y solo se paga con esa pantalla puesta.
- La cola automática (radio) pide canciones a internet cuando la cola se
  acorta; ver la sección 6.

## 4. Lo que cambié en esta ronda

| Cambio | Antes | Ahora |
| --- | --- | --- |
| Lista de relays | 10, de los que 4 servían | 12 probados uno a uno (todos aceptaron 20 eventos seguidos a 2 s); con "La jam por tu túnel" encendido, solo tu servidor |
| A cuántos relays se publica | A todos (10) | A los **3 más sanos**, rotando si uno rechaza; por el túnel, solo a tu servidor |
| Latido del anfitrión | cada 2 s (8 s en pausa) | cada **4 s** (12 s en pausa): los invitados ya calculan la posición entre latidos |
| Tolerancia del invitado | 25 s | 24 s (6 latidos seguidos perdidos) |
| "Tocar la puerta" del invitado | cada 2 s fijo | 2, 4, 8… hasta 15 s |
| Sondeo del anfitrión | cada 500 ms | cada 1 s |
| Lock Wi-Fi | HIGH_PERF (nunca descansa) | LOW_LATENCY en Android 10+ (solo con pantalla encendida), normal con pantalla apagada |
| Log de la jam | 1 escritura en flash por línea | en memoria, a disco cada 2 s o 8 KB; los rechazos se resumen: una línea por relay por minuto con el conteo |
| Diagnóstico del "perdí al anfitrión" | una línea fija | dice cuántos segundos en silencio, qué estado fue el último y cuántos relays había conectados; y avisa cuando el anfitrión vuelve |

Eventos que salen del anfitrión: antes 1 estado / 2 s × 10 relays = **5 por
segundo**; ahora 1 / 4 s × 3 = **0,75 por segundo** (85 % menos). Y los relays
que baneaban ya no están en la lista.

## 5. Lo que aún no puedo medir desde aquí

No tengo tu teléfono: puedo leer el código y el log, no el amperaje. Para
cerrar el diagnóstico con números, con el celular enchufado al PC por USB y la
depuración USB encendida:

```
adb shell dumpsys batterystats --reset
:: deja 30-60 min escuchando (primero sin jam, luego con jam, pantalla apagada)
adb shell dumpsys batterystats > sin-jam.txt
adb shell dumpsys batterystats --reset
adb bugreport bateria.zip
```

`bateria.zip` se abre en Battery Historian (https://batterystats.harvarder.app o
el de Google) y muestra, minuto a minuto, qué tuvo despierto al teléfono: la
radio, el wake lock, el CPU por aplicación. Con eso se ve si Connect o el
reproductor pesan más que la sala. Pásame esos dos `.txt` y los leo.

## 6. Un solo servidor propio: el túnel de Cloudflare

**Conviene, y ya está soportado en la app.** En vez de un relay suelto, la
guía `SERVIDOR-DEBIAN.md` monta **un solo enlace** (`https://musica.tudominio.com`,
vía Cloudflare Tunnel, sin abrir puertos) que lleva tres cosas con el mismo
token: el proxy de música (el audio lo descarga tu Debian y te lo reenvía),
el relay de la jam y las subidas de stickers.

En la app: configura el proxy de música (dirección y token) y enciende
**"La jam por tu túnel"**. Manda el anfitrión: con el interruptor encendido,
la sala usa una sola conexión (tu servidor) y los invitados lo siguen solos;
apagado, usa los relays públicos. Nunca ambos a la vez: eso es lo que baja
el gasto de batería, además de eliminar límites y baneos ajenos.

Lo que **no** resuelve el túnel por sí solo: el gasto de la radio por cada
mensaje. Por eso los cambios del latido y del lock Wi-Fi van aparte.

## 7. La cola automática ("la cola se vacía" pero no es cierto)

Tienes razón en lo que viste: cuando a la cola le queda una canción, la radio
automática genera hasta 100 canciones (normalmente 50). El aviso "la cola se
vacía" sale porque la app mira cuántas canciones **pidieron personas** y no
las que puso la radio. No lo cambié en esta ronda; entra en el plan del DJ
(la cola automática pasa a ser una de las cosas que el anfitrión decide).
