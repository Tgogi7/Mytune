# NepTune Relay · Actualización de radio y Jam

Cambios sobre tu proyecto, listos para compilar en Android Studio.
Todo verificado: el proyecto compila completo (APK debug incluido, con el
código nativo de core). Abre la carpeta en Android Studio y compila como
siempre; nada de tu configuración del servidor Debian cambia.

## NUEVO — ronda 4 del 29 de diciembre: los latidos del invitado (la causa de verdad), el DJ con criterio y los ajustes en su sitio

Leído el log nuevo de la jam con la instrumentación de la ronda 3: **por fin hay causa comprobada
para los "latidos" del invitado Android**. Cada 3 segundos la sala escribía
`sync seeking to close a gap: ~-800 ms … clock gap 0 ms, best round trip none` — el mismo
desfase, una y otra vez, con la diferencia de relojes en 0 y **ningún Pong contado**. Verificado:
`:desktop:compileKotlin`, `:desktop:test` (**182 tests**, 3 nuevos) y `:app:compileDebugKotlin`.

1. **Por qué sonaba entrecortado el invitado Android (y en el PC no).** El reloj del celular
   iba ~800 ms adelantado respecto al PC, y la sala, creyendo que el invitado iba atrás, lo
   **adelantaba de golpe 0,8 s cada 3 segundos**: eso era el "corte y sigue". La diferencia de
   relojes debía corregirla el `Pong` del anfitrión… que **nunca se contaba**: el primer `Pong`
   se comparaba con "mejor tiempo de ida y vuelta hasta ahora" estando este en su valor de
   arranque (un número enorme), y `ese valor + 50` **desbordaba y daba negativo**, así que el
   primer Pong — y todos — se rechazaban. La diferencia quedaba en 0 para siempre. Corregido:
   el primer Pong se acepta siempre, y de ahí en adelante solo uno mejor (o casi igual).
   Además, ahora el log dice al entrar cuánto se diferencia el reloj del anfitrión
   (`the host's clock is ahead of ours by 800 ms`).
2. **Y una red de seguridad para el futuro:** si una búsqueda no mueve el desfase (porque es
   de relojes o de la lectura de la posición, no de la canción), el invitado **deja de buscar
   30 s** en vez de cortar la canción cada 3 s, y lo dice en el log (`seeking didn't move the
   gap… holding off`). Un desfase que sí cambie se sigue corrigiendo como siempre.
3. **El DJ muestra la lista.** Cuando dice "Tengo varias que pueden ser. Responde /cancion y
   el número", ahora **las opciones numeradas van debajo** (antes el mensaje viajaba con la
   lista y quien lo recibía la tiraba: había que adivinar el número). También las ve el
   anfitrión cuando se pregunta a sí mismo.
4. **El DJ entiende a quién y qué le pides** (mismos comandos, más precisos):
   - `/cancion se preparó @@ozuna` — la @@ marca los artistas: si el nombre solo da lugar a
     dudas, el artista las cierra. También un pedazo de letra con @@artista.
   - `/cola 10 ozuna se preparó` — la primera es la mejor coincidencia de eso que pediste;
     **las demás ya no son 10 títulos con las mismas palabras**: son del mismo artista y de lo
     que suena con ella (la radio de la canción). Se acabaron las colas de 10 "Se Preparó
     (versión X)".
   - `/cola 10 @@ozuna @reggaeton` — @@ los artistas, @ el género, `#` cualquier otra cosa.
     Sin marcador, lo que escribas se toma como antes.
   - `/cola 10 azar` — el DJ elige (de lo que la sala ha puesto) y `/cola 10 como esta` — a
     partir de la que suena.
   - `/ayuda` explica todo esto.
5. **Los GIFs se mueven en el buscador del PC** (antes solo el primer fotograma: no había
   forma de saber cuál era hasta enviarlo).
6. **Los GIFs de Android:** la fila "Searching…" que aparecía y desaparecía encima de la
   cuadrícula con cada página hacía saltar el layout con el dedo encima — se quitó (el pie de
   la propia cuadrícula ya indica la carga). Y el buscador deja en el log de la jam una línea
   por página (`gif the picker's page …`), en los dos, para ver de una vez por qué se recarga
   en vez de paginar si vuelve a pasar.
7. **El log de la jam en Android ya no tiene tope de 400 KB:** sin límite, como en el PC (se
   puede vaciar desde Ajustes como siempre).
8. **Los ajustes de Android, en capas como el resto:** "Listen together" es ahora una fila
   más de la lista de Ajustes (dentro de "Listening") que abre **su propia página** con las
   tres cosas: el servidor de la jam (dirección, token y el interruptor), el servidor de
   stickers y GIFs, y el log. Ya no están tiradas arriba de los ajustes.
9. **Los ajustes del PC arreglados:** en "Listen together" las dos tarjetas se dibujaban una
   ENCIMA de la otra (la sección nueva y la del log compartían el mismo hueco: texto sobre
   texto, botones inalcanzables, por eso había que usar Tab). Ahora van apiladas. Verificado
   con una captura del propio panel (SettingsShots, que ahora también fotografía "LISTEN").

**Lo que se vio en los logs y sigue abierto:** el PC como invitado salió y volvió a entrar a la
sala cinco veces (21:23–21:45 del día anterior) porque dejaba de RECIBIR mensajes aunque podía
enviar — con tu Debian de servidor también pasó dos veces al principio y luego se quedó bien.
El Android invitado también se quedó 69 segundos sin avanzar (00:17–00:18, su canción
congelada mientras el PC seguía): eso es la conexión del invitado descargando la canción, no
la sala. Si vuelve a pasar lo de recibir, el log sin tope y las líneas `gif`/`sync` lo dirán.

## NUEVO — ronda 3 del 29 de diciembre: el túnel propio de la jam, el DJ del anfitrión y los cortes del invitado

Corrige lo que salió mal con la ronda 2 al probarlo en serio (PC con Windows y un Android),
leyendo los dos logs de la jam. Todo en Android y en PC a la vez, porque la sala es el mismo
código en los dos. Verificado: `:desktop:compileKotlin`, `:desktop:test` (**181 tests**, 3
nuevos) y `:app:compileDebugKotlin`, los tres en verde. Lo de dos aparatos (punto 6) es tuyo.

1. **La app ya no se cierra al crear o entrar a una sala con "La jam por tu túnel" encendido.**
   La dirección del relay se armaba con una herramienta que solo admite `http`/`https` y
   reventaba con `unexpected scheme: wss` (en la tablet al entrar, en el celular al crear). Ahora
   la dirección se comprueba y el `wss://` se escribe como texto; si algo falla, la sala va por
   los relays públicos y nada se cierra. También acepta una dirección pegada como `wss://…`.
2. **El DJ ya responde al anfitrión.** `/cola 10 morat` escrito por el anfitrión se enviaba a los
   relays y nunca volvía (cada aparato descarta sus propios mensajes), así que DJ Nep no hacía
   nada; a los invitados sí les funcionaba. Ahora la petición del anfitrión va directa al DJ.
   Test nuevo: el anfitrión pide `/cola 2` y su cola crece en 2, con la línea del DJ.
3. **La música y la jam ya no comparten servidor.** "La jam por tu túnel" tomaba la dirección y
   el token del **proxy de música**, así que usar el túnel obligaba a pasar la música por el
   servidor. Ahora la jam tiene sus propios campos (dirección y token del túnel), guardados
   aparte, y el proxy de música vuelve a ser solo para quien usa una VPN que bloquea el audio.
   - **PC:** el interruptor salió de "Music proxy". En "Listen together" hay una sección nueva,
     "The jam by your tunnel", con dirección, token y el interruptor.
   - **Android:** el log de la jam, el servidor de stickers y el interruptor estaban sueltos
     arriba de los ajustes. Ahora es **una sola sección "Listen together"** con su título, en
     este orden: **Servidor de la jam** (dirección, token, Guardar y el interruptor "La jam por
     túnel"), **Servidor de stickers y GIFs**, **Log de la jam**.
   - Con el interruptor encendido y la dirección vacía, la sala va por los relays públicos y el
     log dice `the jam would go by the house's tunnel, but no address is set`.
   - La dirección `trycloudflare.com` **cambia cada vez que reinicias el túnel**: actualízala ahí.
4. **Un invitado que cambia de camino ya no deja viva la sala vieja.** Al probar el otro camino
   (12 s sin anfitrión) se abría la nueva sin cerrar la anterior, que seguía conectada y
   gastando batería. Ahora se cierra primero.
5. **El invitado ya no suena entrecortado por dos causas que estaban en el código** (los logs
   no traían líneas de búsqueda ni de pausa, así que no se puede afirmar cuál fue la tuya; por
   eso se añadió lo del punto 7):
   - **El atasco de un instante en el anfitrión ya no pausa a todos.** El anfitrión avisaba
     `playing = false` en cuanto su reproductor "cargaba" un instante (un cambio de calidad que
     reabre la canción, una rebuferrada breve), y **todos los invitados se pausaban y seguían**.
     En el log del PC hay una de esas a las 20:06:02 (`host: paused Tutu` y `host: playing Tutu`
     en el mismo segundo). Ahora solo se avisa pausa si el atasco dura más de 2 s. Test nuevo.
   - **El invitado solo busca cuando seguro está desfasado.** Buscaba en cuanto una lectura
     pasaba de 400 ms, y una lectura aislada que saltara cortaba la canción. Ahora hace falta
     que el desfase supere 400 ms en dos comprobaciones seguidas y que hayan pasado 3 s desde
     la última búsqueda. La corrección fina por velocidad sigue igual. Test nuevo.
6. **La jam ya no tira la app.** Crear sala, entrar y cambiar de camino no pueden lanzar un
   error que cierre la app: si fallan, se escribe en el log de la jam (etiqueta `error`) y sale
   un aviso ("The room couldn't be opened. Try again.").
7. **Los cierres inesperados dejan rastro y se pueden compartir.**
   - Android ya guardaba la última caída; ahora guarda además `files/crash/ultimo-crash.txt`
     con fecha, versión de la app y modelo, y **al reabrir la app sale un aviso**: "La app se
     cerró de forma inesperada", el error en sus primeras líneas, y dos botones, **Compartir**
     (el diálogo de compartir de Android con el archivo) y **Cerrar**. Se muestra una vez por
     caída.
   - PC: la caída también se escribe en el log de la jam (`error`).
   - El log de la jam del invitado anota ahora cada búsqueda por desfase (desfase, posición
     objetivo y actual, diferencia de relojes y mejor tiempo de id y vuelta), cada pausa o
     reanudación que el anfitrión manda, y cada atasco largo del anfitrión. Las líneas del DJ
     llevan el texto de lo que dijo (antes salía vacío: `the DJ said to the room:` a secas).
8. **Cómo probar el corte del invitado (punto 5):** tras escuchar una canción entera en el
   invitado, exporta el log de la jam del invitado. Si aparecen líneas `sync … seeking to close
   a gap` seguidas, el problema es de relojes o de posición; si aparecen `sync … the host said
   pause` y `… play` seguidos, el anfitrión está pausando la sala (su conexión o su reproductor);
   si no aparece ninguna de las dos y aun así se corta, el corte es del reproductor del
   invitado y no de la sala.

**Lo que se vio en los logs y no se tocó:** el PC como invitado salió y volvió a entrar a la
misma sala cinco veces entre las 21:23 y las 21:45 (sin el mensaje de cambio de camino, así
que no fue automático: fue el botón Unirse o el enlace de invitación). Y a las 22:38 el Android
perdió al anfitrión (`lost touch with the host`, 24 s sin noticias) aunque el chat seguía
llegando: eso es del lado del anfitrión (Valerie) y el log nuevo del punto 7 lo dirá la próxima.

## NUEVO — ronda 2 del 29 de diciembre: el túnel de Cloudflare y DJ Nep funcionando

**Todo por tu Debian: música y jam por el mismo enlace y token**
- `SERVIDOR-DEBIAN.md` se reescribió entero como la guía exacta de montaje
  con **Cloudflare Tunnel** (sin abrir puertos, sin DuckDNS): un dominio
  `https://musica.tudominio.com` y un token. El servidor son tres cosas
  detrás de un Caddy local: el proxy de música (`proxy.py`, entrega el audio
  que yt-dlp resuelve), el relay de la jam (`nostr-rs-relay`) y las subidas
  de stickers. Los tres archivos están en `services/mytune-server/` y
  también copiados dentro de la guía.
- En la app: el proxy de música se configura como siempre (dirección, token,
  calidad) y la jam tiene **un solo interruptor, "La jam por tu túnel"**
  (celular: tarjeta junto a "Un servidor tuyo"; PC: al final de "Music
  proxy"). La app arma sola la dirección del relay a partir de la dirección
  del proxy (`wss://…/relay?token=…`).
- **Manda el anfitrión.** Con el interruptor encendido, la sala que organizas
  va solo por tu servidor (una conexión, no doce). Apagado, va solo por los
  relays públicos. Los invitados siguen al anfitrión: miran primero donde
  diga su propio interruptor y, si a los 12 segundos no hay anfitrión ahí,
  prueban el otro camino y se quedan donde esté. Nunca están los dos activos.
- El ajuste "Un relay propio" de la ronda anterior desaparece (lo reemplaza
  este). En el log: `the room travels by the house's tunnel` o `…by the
  public relays`.

**DJ Nep ya funciona (sin IA, gratis, en Android y PC)**
- `/cola 10 reggaeton para bailar`: busca en el catálogo, quita lo que la sala
  ya puso o tiene en cola, intercala artistas y añade al final con la
  etiqueta **DJ Nep**; luego dice en el chat qué puso y para quién.
- `/cancion despacito` (o un pedazo de letra): si la coincidencia es clara,
  la añade y lo dice; si no, responde **solo a quien pidió** con hasta tres
  opciones numeradas y espera `/cancion 2`.
- `/hola` sigue siendo texto normal; `/ayuda` muestra lo que se puede pedir.
- Nuevo interruptor del anfitrión: **"Mantener la cola llena"** — cuando
  queda una canción o menos, DJ Nep pone diez más según lo último que sonó
  (la radio de esa canción), en vez de la radio automática de siempre.
- Un test nuevo de la sala (anfitrión + invitado en memoria) recorre el
  camino entero: el comando sale del invitado, no aparece como chat, las
  canciones entran con etiqueta "DJ Nep" en ambas pantallas y la respuesta
  vuelve. Otro test comprueba la lectura de comandos.
- Sobre lo que viste ("pedí algo y nunca contestó"): en la ronda anterior el
  anfitrión respondía en privado que la elección de canciones aún no estaba
  conectada; esa respuesta viajaba solo al que pidió. Ahora hay respuesta y
  canciones. Si vuelve a no contestar, el log de la jam dice qué pasó
  (`dj … asked by command`, y `error … the DJ couldn't answer`).

**Planes**
- `Plan-DJ-IA-v2.md` actualizado con tus decisiones (DJ Nep, sin voz, sin
  conversación, cola que se rellena sola).
- `Plan-DJ-IA-v3.md`: el plan completo de la parte de IA (un solo cliente
  para LM Studio, Ollama, Gemini, Groq y OpenRouter; presupuesto por sala;
  qué ve y qué no ve la IA).

## NUEVO — ronda del 29 de diciembre: relays, batería, GIF, chat y el camino del DJ

**Por qué se perdía el contacto con el anfitrión (y se gastaba tanta batería)**
- El log de 16 minutos que pasaste lo dice: **1 260 eventos rechazados** por
  los relays públicos (damus.io baneó al teléfono a los 32 segundos de abrir
  la sala; oxtr.dev bloquea este tipo de mensajes), y de los 10 relays de la
  lista solo 4 respondían de verdad (nos.lol, nostr.mom y relay.nostr.band
  están muertos; wellorder responde 503). Por eso la app decía "5 o 6 relays".
- El anfitrión publicaba su estado cada 2 segundos a los 10 relays a la vez:
  5 eventos por segundo saliendo del teléfono, con el PC de la casa contando
  en la misma IP. Los relays tienen límites y lo castigaron.
- Probeta aparte: publiqué eventos firmados como lo hace la app, cada 2 s,
  durante un minuto, en cientos de relays públicos. **La lista nueva tiene 12
  que aceptaron los 20 eventos seguidos** (primal, snort, nostr.net,
  offchain, dev.relay.stream, bucket.coracle.social, blossom.circum.space,
  gnostr.com, bitcoiner.social, hasky.chat, archive.purplerelay.com,
  fanfares.nostr1.com). damus y los muertos salieron.

**Los relays: publicar menos, publicar mejor**
- Cada evento se publica ahora en **los 3 relays más sanos** (los que tomaron
  eventos hace menos tiempo), no en todos; uno que rechaza se deja reposar
  (2 min, o 15 si fue un ban) y el siguiente toma su lugar. Todos los relays
  siguen oyendo, así el invitado oye al anfitrión por los que compartan.
- Latido del anfitrión: cada **4 s** (12 s en pausa) en vez de 2 s. Los
  invitados ya calculan la posición entre latidos; se mantienen en paso igual.
- El invitado que no ve al anfitrión "toca la puerta" con espera creciente
  (2, 4, 8… hasta 15 s) en vez de cada 2 s fijo.
- Resultado: de 5 eventos/s a 0,75 eventos/s desde el anfitrión (85 % menos).

**Un relay propio (tu Debian), ya soportado**
- Ajustes → Listen together → **"Un relay propio"** (celular: junto a "Un
  servidor tuyo"; PC: al final de Listen together). Con la dirección puesta,
  tu relay va primero y los públicos quedan de respaldo: si tu servidor se
  cae, la sala sigue sin que nadie lo note. Las instrucciones de montarlo
  (Docker + Caddy, 10 minutos) están en `SERVIDOR-DEBIAN.md`, paso 6.

**Batería en la jam**
- El lock de Wi-Fi pasa de "alto rendimiento" (la radio nunca descansa) a
  baja latencia con pantalla encendida y normal con pantalla apagada.
- El log de la jam ya no escribe en la flash una vez por línea: junta las
  líneas en memoria y las escribe cada 2 s; los rechazos de un relay se
  resumen (una línea por relay por minuto, con el conteo) en vez de 1 260
  líneas. Antes el log era el escritor más ocupado de la sala.
- El sondeo del anfitrión baja de cada 500 ms a cada 1 s.
- El diagnóstico "Se perdió el contacto con el anfitrión" ahora dice en el
  log cuántos segundos en silencio, cuál fue el último estado y cuántos
  relays había; y anota cuando el anfitrión vuelve.
- Sin jam: Connect (la sincronización entre tus dispositivos) usa los mismos
  relays con un latido cada 1 s cuando tienes sesión iniciada; se beneficia
  de los cambios de relays, pero si no lo usas, apágalo. El análisis completo,
  con cómo medir el resto con `adb`, está en `Analisis-Bateria-y-Relays.md`.

**Los GIFs que se quedaban "cargando" en el celular**
- La causa: la búsqueda pedía a Tenor el GIF a tamaño completo, y uno de los
  que enviaste pesa **12,8 MB**; el celular cortaba a 6 MB y lo rechazaba en
  silencio (en el PC bajaba entero, por eso allí salía, lento). Ahora se pide
  el formato mediano de Tenor (la misma imagen a 360 px, 3–4 veces más
  ligero), el tope del celular sube a 20 MB y las descargas llevan un
  identificador de navegador y un tiempo máximo.
- Los GIF ya vistos se guardan en memoria: al bajar y volver a subir por el
  chat ya no se descargan y se reinician desde el primer fotograma.

**El chat del PC se baja solo cuando llega algo**
- Se arregló lo de "solo baja cuando envío yo": la lista decidía si estabas al
  final *después* de que la línea nueva ya estaba dentro, y por eso nunca
  estaba al final. Ahora lo recuerda de antes, y si ruedas hasta el final
  vuelve a seguirte; si te alejas, te deja leer.

**Traducciones: 705 textos más en español**
- El buscador de textos del repo nunca miraba la carpeta `desktop/`: había
  **717 textos del PC sin traducir**, y 194 viejos de Android. Se tradujeron
  los que son de pantalla (se descartaron SQL, rutas e identificadores) y se
  añadieron a `es.json`. El buscador ahora incluye `desktop/`, así la próxima
  ronda no se escapa nada. Los otros idiomas siguen como estaban.

**El DJ: el camino preparado (Android y PC)**
- Comandos: un mensaje que empieza con `/` o `@` (solo al inicio) se lee como
  comando. `/ayuda` muestra lo que se puede pedir; `/cola 10 reggaeton para
  bailar` pide una cola; `/cancion despacito` (o un pedazo de letra) pide
  una. Un comando válido **no se envía a los demás**; uno que no existe
  (`/hola`) se manda como texto normal. Acepta nombres en español e inglés.
- Mientras escribes uno, el chat muestra encima del campo qué acepta el DJ
  (o que está apagado).
- En los ajustes de la sala (anfitrión): tarjeta **"El DJ"** con tres
  interruptores (encendido, colas por comando, una canción por comando).
- Protocolo nuevo, compatible hacia atrás: el estado dice qué permite el DJ;
  las peticiones van solo al anfitrión; las líneas del DJ entran bajo «DJ».
- Lo que falta y es la fase 1 del plan: el "cerebro" que elige las
  canciones (`DjBrain`). Por ahora el anfitrión responde al que pide que aún
  no está conectado. El plan completo, reescrito según tus correcciones y con
  el análisis de qué IA usar (y por qué no necesita internet), está en
  `Plan-DJ-IA-v2.md`.

**Verificado aquí**
- `:desktop:compileKotlin` sin errores; `:desktop:test` en verde: **178
  tests, 0 fallos** (los de red viva y capturas se saltan solos);
  `:app:compileDebugKotlin` compila con estos cambios.

## 0. NUEVO (la ronda de estabilidad del PC: los bugs de la jam, uno a uno)

**PC: el chat ya no se congela ni deja de recibir**
- La causa de raíz: un solo mensaje que fallaba al abrir o al manejar
  MATABA el hilo que escucha la sala — y con él todo lo que llega: chat,
  voz, estados de la cola. Ahora cada mensaje problemático se dice en el
  log y se salta: la escucha sigue viva pase lo que pase. Un test nuevo
  (un mensaje envenenado y un receptor de voz que explota) lo deja
  probado: el chat sigue llegando después de ambos.
- El buffer de eventos de los relays pasa de 256 a 1024, y si alguna vez
  se llenara, se dice en el log en vez de perder mensajes en silencio.
- El bucle de ENVÍO igual: un mensaje que no pueda sellarse ya no termina
  la cola de salida (antes: "envía pero no recibe" al revés también).

**PC: responder con doble clic, reaccionar con clic derecho (como WhatsApp Web)**
- Doble clic en la burbuja = responderla. Clic derecho = los seis emojis
  (elige uno para reaccionar; el mismo otra vez te lo quita) más el botón
  de responder y la X para cerrar. El menú FLOTA sobre la burbuja sin
  mover nada: lo que había antes (aparecer al pasar el ratón al lado de
  la burbuja) empujaba la burbuja, se des-colgaba el hover, volvía a
  colgarse… las burbujas "girando" a izquierda y derecha sin dejar
  clicar NADA: era eso. Ya no existe.
- Los chips de reacciones bajo la burbuja siguen: un clic en el emoji
  agrega/quita el tuyo.
- El chat ya no te arrastra al final: solo se baja a lo nuevo si ya
  estabas al final (o lo nuevo es tuyo). Leer hacia atrás o copiar algo
  ya no se interrumpe con cada mensaje que llega.

**PC: escribir en el chat ya no salta canciones ni pausa**
- Mientras el cursor esté en un campo (el del chat, el de búsqueda, el de
  Ajustes), el teclado es de lo que escribes: L, espacio, M, S y compañía
  ya no disparan letras-atajos de la ventana. Al salir del campo,
  vuelven.

**PC: la cola de la jam es TU cola (una sola, no dos)**
- "Up next" (el panel Q y la página de la cola) muestra AHORA la cola
  REAL de la sala, la misma que ve todo el mundo, con su etiqueta de
  quién puso cada canción y su color. Lo que dice el panel y lo que
  suena a continuación ya no pueden discrepar.
- La causa de que "parecieran dos colas": con una sala activa, el
  AutoPlay y la radio rellenaban/reordenaban la cola LOCAL cuando la
  música se acababa — el PC se quedaba "independiente" del anfitrión.
  Ahora, dentro de una sala, nada automático toca la cola: ni autoplay,
  ni la radio, ni el reordenado "inteligente" tras un skip. La cola es
  de la sala y solo la sala la mueve.
- Añadir canciones estando en sala (desde el menú de cualquier canción,
  o "Play next"/"Add to queue" de cualquier lista) va TODO por la sala:
  llega a la cola del anfitrión, va al FINAL (no se cuela encima de
  nadie) y con la etiqueta de quién la puso.

**PC: las etiquetas de quién puso la canción, con su color**
- En la cola de la sala y en "Up next": el nombre sobre su chip de color,
  como en el teléfono. Y ya se marcan bien TODOS los caminos: las
  canciones que el anfitrión reproduce de una playlist/álbum suyo
  también dicen que las puso él.

**PC: la llamada — me escuchan… y ahora también escucho**
- La causa: el hilo que oye la voz de cada persona TERMINABA tras 3
  segundos sin un trocito nuevo; a partir de ahí, todo lo que llegó
  después no sonaba nunca más. Ahora el hilo vive mientras dure el
  clip: los silencios entre palabras no te dejan sordo.
- Además el encabezado de audio ya se construye con los datos REALES del
  códec que trae el teléfono (antes asumía AAC-LC/16k/mono fijo), y
  cualquier fallo al decodificar o abrir el altavoz se dice en el log
  en vez de tragarse en silencio.

**PC: los GIFs que llegan se MUEVEN**
- Los GIFs en las burbujas ahora se decodifican fotograma a fotograma
  (por el FFmpeg que ya usa la app) y se reproducen en bucle, con su
  duración propia: lo que te llega se mueve igual que en el teléfono del
  otro. También valen para WebP animados y vídeos cortos por enlace.

**PC: el LOG de la jam (sin límite, exportable, vaciable)**
- La caja negra del PC: Ajustes → Listen together. TODO lo que pasa en
  una sala se escribe con fecha y hora en ~/.opentune/files/jam-log.txt:
  entrar y salir, qué suena, cada mensaje de chat que entra y sale, las
  reacciones, la voz, cada cambio de cola y quién lo hizo, qué relay
  conectó o se cayó y con qué error… y cualquier cosa que falle, con su
  error exacto.
- SIN límite de tamaño (el teléfono recorta a 400KB; el PC guarda la
  sesión entera). Se exporta como archivo (botón Export the log) y se
  vacía cuando quieras (Empty the log). Cuando algo raro pase en la
  próxima prueba cruzada: exporta el de cada lado y ahí está la
  respuesta de qué pasó.

**Android: la cola se arrastra DE VERDAD (fin del "sube una y se acomoda")**
- La causa: al arrastrar, la lista se re-ordenaba BAJO el dedo en cada
  fila cruzada y eso mataba el gesto en seco — soltar, volver a tocar,
  otra fila: 20 toques para 20 puestos. Ahora la fila sigue el dedo hasta
  donde quieras llevarla (la lista camina sola al llegar a los topes,
  igual que antes) y al SOLTAR se mueve de una vez los puestos que hayas
  cruzado. Una sola agarrada = cualquier distancia.
- La agarradera pasa de 22dp a 44dp de área de toque: se agarra a la
  primera.
- Y al soltar, la lista se relee de la sala tal cual está (si el
  anfitrión cambió algo mientras arrastrabas, se muestra lo real, sin
  filas repetidas ni desaparecidas).

**Android: los GIFs del fondo ya no "recargan los mismos"**
- Cuando una página de Tenor ya no trae nada nuevo (o devuelve el mismo
  token de página), la búsqueda se da por terminada y avisa — en vez de
  pedir la misma página para siempre y parecer que "recarga" siempre lo
  mismo. Lo mismo en el PC, que tenía el mismo bucle.

**Verificado aquí**
- :desktop:compileKotlin sin errores; los tests del escritorio en verde,
  incluido el nuevo test de mensajes envenenados; :app:compileDebugKotlin
  también compila con estos cambios.

## 0a. NUEVO (la ronda del escritorio: Mytune para Windows)

**El repo ahora es el monorepo completo del oficial**
- Este repositorio ya no es solo Android: es el monorepo del NepTune
  oficial (con su historia) más TODO nuestro trabajo encima. En la misma
  carpeta viven ahora la app Android (la tuya, exacta a como estaba), la
  app de escritorio para Windows/macOS/Linux (desktop/), y el resto de
  plataformas del oficial (TV, reloj, iOS, web — sin tocar, para que las
  futuras actualizaciones del oficial entren baratas). app/ y core/ son
  EXACTAMENTE los de tu GitHub: para las amigas no cambia un píxel, y la
  APK que salga de aquí es la misma de siempre.

**La versión de PC (desktop/) ya habla TODO nuestro idioma del jam**
- El chat completo: reacciones con emojis (pasando el ratón por la burbuja),
  respuestas citadas, «escribiendo…», los ticks de leído (relojito mientras
  viaja, un tick entregado, dos grises en pantalla, dos blancos leídos),
  y textos de hasta 2000 caracteres.
- Los stickers del teléfono Y la búsqueda de GIFs de Tenor, con scroll
  infinito: una hoja encima del campo de escribir (botoncito de rejilla =
  stickers, del infinito = GIFs). Los stickers se importan desde el disco
  del PC (botón «Add pictures») y se borran con la X al pasar el ratón.
- Las notas de voz: se ESCUCHAN en el PC (botón de play en la burbuja) y se
  GRABAN desde el PC (el micrófono en el campo de escribir). El audio va
  por AAC con FFmpeg, el mismo formato del teléfono: nadie nota quién
  habló desde dónde.
- La llamada de la sala: botón «Call the room» en la cabecera; al entrar,
  el micro abre y solo envía cuando hablas (la puertecita verde en los
  avatares de quien habla). Silenciar y salir de la llamada, ahí mismo.
- La cola de la sala, como todos la ven, con ARRASTRE DE RATÓN: agarra la
  agarradera, lleva la canción, suéltala. Con su «pedida por Fulanito».
  El anfitrión mueve; un invitado, si el anfitrión da los controles.
- El proxy Debian de la música también en el PC: Ajustes → Playback →
  Music proxy (dirección, token y calidad, los mismos campos del móvil).
  Cuando la VPN bloquee el audio, el PC también lo esquiva por tu servidor.
- Verificado aquí: :desktop:compileKotlin sin errores y los 175 tests del
  escritorio en verde (incluida una sala real anfitrión+invitado).

**Cómo se arranca la de PC** (guía completa en MYTUNE-WINDOWS.md)
- En Windows con Java 17+: `gradlew :desktop:run` y se abre la ventana.
- El instalador (setup.exe + msi) lo fabrica gratis GitHub Actions al
  pushear con etiqueta — llega hecho, sin compilar nada a mano.

## 0b. NUEVO (ronda del arrastre fino, los GIFs y el plan del DJ)

**La cola se arrastra como debe**
- Tocar la agarradera y arrastrar ya no pelea con la pantalla: el gesto es
  de la agarradera desde el primer píxel (la lista no puede robarlo para
  hacer scroll). La fila sigue el dedo, se reordena al pasar sobre cada
  canción, y al acercarla al tope o al fondo del panel la lista CAMINA SOLA
  en esa dirección (el dedo quieto, la lista deslizándose debajo): subir una
  canción diez puestos es un solo arrastre. Donde la sueltas, ahí se queda,
  con su sombrita mientras la llevas.

**Los GIFs: sin repetidos y de verdad infinitos**
- La búsqueda de GIFs ahora usa la API propia de Tenor (la misma que usa
  tenor.com en el navegador, sin cuenta ni registro): cada página trae
  resultados NUEVOS por siempre — scroll al fondo y sigue trayendo — sin el
  baile de "recarga y repite los mismos". Al agotarse la búsqueda avisa
  "No hay más GIFs para esta búsqueda" en lugar de fingir que hay más.

**El chat principal no vuelve al inicio**
- Un dedo sobre el chat es sagrado: mientras tocas la lista (leyendo,
  eligiendo, copiando) NADA la mueve — ni un mensaje nuevo ni el teclado.
  Y la posición queda ANCLADA a la línea que estabas viendo: aunque la
  pantalla se remonte por lo que sea, vuelve exactamente a donde la dejaste
  y no al principio. (El mismo blindaje del chat del panel, ahora en los
  dos.)

**Stickers y GIFs también desde el chat de la cola, teclado mediante**
- El panel se acomoda ahora sobre el teclado (como la pantalla principal):
  el campo y sus botones quedan a la vista mientras escribes. El botón de
  stickers/GIFs del chat de la cola abre la hoja completa (cierra el
  teclado para ella, como WhatsApp cambia teclado por panel) y enviar
  stickers y GIFs desde ahí va igual que en el chat principal.

**Mensajes mucho más largos**
- El límite de texto pasa de 300 a 2.000 caracteres en todos los chats
  (isla y panel): historias enteras caben ya.

## 0a. NUEVO (ronda de las reacciones y el chat de WhatsApp)

**AVISO DE COMPILACIÓN — el SDK de Google cambió (dic. 2026)**
- Google ahora empaqueta la plataforma API 37 como «android-37.0» (versionado
  por minor). El proyecto se actualizó para seguirla: **AGP 8.13.0** y
  **Gradle 8.13** (antes 8.10.1 / 8.11.1), y `compileSdkVersion("android-37.0")`
  en los dos módulos (app y core). Al abrir en Android Studio te pedirá
  sincronizar con el Gradle nuevo — dale y descarga solito. Si tu Android
  Studio es muy viejo, actualízalo (Ladybug o más nuevo).

**El bicho del salto al inicio — encontrado y matado**
- La lista del chat se guiaba por el PUESTO de cada mensaje, no por su
  nombre: cuando el chat pasaba de 100 líneas, cada línea nueva corría TODAS
  las claves y cada burbuja se recreaba (gestos, animaciones, lo que tenías
  bajo el dedo). Eso era el "se me reinicia el chat y copio mal". Ahora
  cada línea tiene su propio nombre (las del sistema también) y la lista
  se guía por él: recortar el chat ya no toca nada de lo que ves.
- El teclado ya no sacude el chat: solo sigue el final cuando el teclado
  SUBE de verdad, no en cada parpadeo de su barra de sugerencias.

**Copiar como WhatsApp (tocar y sostener)**
- Sostén una burbuja: sale el menú con los emojis (❤️ 😂 😮 😢 🙏 👍),
  Responder y Copiar. Copiar ya no depende de seleccionar texto frágil:
  va directo al portapapeles y avisa "Copiado". El menú está en los dos
  chats (el de la jam y el del panel).

**Reacciones con emoji**
- Elige un emoji del menú y la burbuja lo lleva como chip (con cuántos lo
  pusieron; mantener el chip dice quiénes). Tu propio emoji va resaltado;
  tocarlo de nuevo lo quita, como el corazón de WhatsApp.

**El chat del panel, ahora sí un chat completo**
- Abajo de "sonando": quiénes están (caritas y cuántos), el botón de la
  llamada y su micrófono, y un engranaje que salta a los ajustes de la sala
  (que siguen en la pestaña de la cola, con su propio micrófono ahora).
- El chat muestra los últimos 30 leídos + todos los no leídos, con barra
  propia, y abajo EL CAMPO: escribir y enviar, stickers/GIFs con el botón,
  responder desde el menú, la cita con su X para quitarla, y el aviso de
  "está escribiendo…". Atrás vuelve a la cola; tocar afuera cierra todo.

**El aviso de arriba, fino**
- Solo avisa de mensajes DE LOS DEMÁS (tuyos nunca) y solo si NO estás ya
  viendo un chat: ni en la pantalla de la jam ni con el chat del panel
  abierto. En la biblioteca, el inicio, buscando, donde sea: ahí sí avisa.

**La numeración volvió**
- Las filas de la cola traen su número otra vez (era bueno, sí), con la
  agarradera de arrastre a su izquierda: número y mano, los dos.

## 0. NUEVO en esta versión: respuestas, ticks verdaderos y el chat en todas partes

**Respuestas estilo WhatsApp**
- Desliza un mensaje hacia el centro de la pantalla (los recibidos hacia la
  derecha, los tuyos hacia la izquierda): la burbuja sigue el dedo, aparece
  la flechita de responder, y al soltar la cita queda lista arriba del
  campo. Se escribe y se envía: llega con la cita dibujada (nombre en
  color y vista previa), igual que WhatsApp. La cita viaja dentro del
  mensaje cifrado.

**Palomitas verdaderas (reloj → ✓ → ✓✓ → ✓✓ azules)**
- Lo que dicen ahora es verdad, nada de adornos: un reloj mientras ningún
  relay ha tomado tu mensaje; una ✓ cuando ya está en camino; ✓✓ cuando
  el teléfono del otro DICE que lo tiene (nuevo acuse de llegada, por
  lotes para no malgastar eventos); y ✓✓ azules cuando lo leyó. Si el
  "lo tengo" o el "lo leí" se pierden en una caída de red, al reconectar
  se vuelven a enviar los dos.
- Ojo: tu amiga necesita esta misma versión para que te salgan las ✓✓
  (los acuses son nuevos); las azules ya salían.

**El chat, desde cualquier pantalla**
- En el panel de la cola (que ya está en todas las pantallas de la app)
  hay un botón "Chat" abajo con cuántos nuevos hay: abre el chat dentro
  del panel — los últimos 10 leídos y TODOS los no leídos, para que nada
  se te escape sin arrastrar toda la conversación. Atrás vuelve a la cola;
  otro atrás (o tocar afuera) cierra el panel.
- Si llega algo mientras no estás en la pantalla de la jam, avisa arriba
  qué es: "Tgg envió un sticker" / "...un GIF" / "...una nota de voz".

**La cola, con mano propia**
- Las flechitas de subir/bajar se fueron: cada canción tiene la agarradera
  (el cosito con rayitas) — se toca, se arrastra y se suelta donde va,
  de una sola tirada aunque la canción esté al final de la cola.
- Arriba del panel ahora dice qué está SONANDO: canción, artista, quién la
  puso (nada si se puso sola — la radio), y una barrita de avance con el
  minuto donde va la sala. Sin controles: informa, no maneja.
- La cola ya no se corta en 15: ahora lleva hasta 100 canciones.

**Stickers**
- La hoja dice cuántos hay ("N aquí") — así se ve si el paquete tiene todo
  lo que debería.
- Tocar un sticker que no se puede leer ya no es silencio: avisa "No se
  pudo leer ese".
- El botón de WhatsApp prueba las carpetas de todas las versiones; si tu
  teléfono (o el de tu amiga) tiene los stickers en otra carpeta, al no
  hallarlas abre solo el selector de carpetas para señalarla.
- LO DE "FAVORITOS": los stickers que marcas con ♥ en WhatsApp viven en
  el almacén PRIVADO de WhatsApp (acceso solo con root) — NINGUNA app
  puede leerlos de ahí. Truco honesto: mándatelos a ti misma en un chat
  de WhatsApp (quedan en la carpeta de media) y luego sí salen con el
  botón.
- El buscador de GIFs ya no se queda en la primera tanda: al llegar al
  final trae más solo (Tenor → stickers animados de Tenor → Giphy), hasta
  agotar la búsqueda.

**Stickers con sonido (investigado)**
- WhatsApp los estrenó en diciembre 2026: son VIDEOS cortos con audio.
  Los nuestros serían lo mismo — un videíto en la burbuja. Eso va de la
  mano con "enviar fotos y videos" (ver abajo), mismo tren.

**Fotos y videos (veredicto honesto)**
- FOTOS: ya funcionan hoy — el teclado entrega cualquier imagen y la app
  la envía sellada (chiquita) o por enlace (pesada). Nada que romper.
- VIDEOS: mejor en veremos por ahora — un video típico son 10-50 MB; con
  tu subida de ~4 Mbps tardarían 20-100 s por envío y el reproductor en
  el chat es una obra aparte. Cuando lo hagamos, tu servidor Debian (la
  guía nueva) lo lleva sin sudar.

**Tu Debian como servidor de la jam (guía completa: SERVIDOR-DEBIAN.md)**
- Veredicto: el chat y la jam se quedan en los relays (sin dueño, cifrado,
  sin puntos de falla); tu Debian entra como ALMACÉN de stickers y GIFs:
  Ajustes → "Un servidor tuyo" → pones la dirección y todos los stickers
  viajan por tu propio cable, sin catbox ni envs ni baneos ajenos. Si tu
  servidor está apagado, la app cae a los públicos sola.
- La guía (Caddy + PHP + HTTPS gratis + DDNS + limpieza de archivos) está
  en SERVIDOR-DEBIAN.md, paso a paso, con la prueba con curl.

**Además, por debajo**
- Dos relays más al grupo (diez en total): menos ventanas de baneo.
- El aviso de "escribiendo..." sigue cada 6 s; los acuses van en lotes de
  1,5 s para no gastar eventos de los que los relays miden (60/min).

## 0b. Lo de la ronda anterior (los pesados van por enlace)

**Stickers y GIFs pesados — enteros y moviéndose**
- El chat viaja sellado por relays públicos que limitan cada mensaje (~64KB).
  Un sticker animado no se puede comprimir sin congelarlo, así que los pesados
  se alojan en un host gratuito y sin cuenta y en el mensaje viaja solo el
  enlace, sellado como todo lo demás. El que lo recibe lo ve entero y
  moviéndose — el enlace es solo el transporte; lo que se ve es el GIF.
- Tres hosts en cadena (el primero que contesta gana): catbox.moe
  (gratuito, sin cuenta, guarda para siempre, hasta 200MB por archivo),
  envs.sh y 0x0.st (guardan al menos un mes, casi siempre mucho más).
  Pixeldrain salió de la cadena: ahora exige cuenta. La app recuerda el
  último que SÍ funcionó y lo intenta primero la próxima vez, para no
  repetir la espera en redes donde uno no entra.
- El mismo sticker no se sube dos veces: se recuerda lo ya subido (por su
  contenido), así que mandar el mismo 100 veces no crea 100 copias.
- ¿Por qué permanente y no "que se borre en un día"? Porque un chat se
  relee: un sticker que caduca rompería todos los mensajes viejos al día
  siguiente. Y el volumen de un chat (unos KB por sticker) es nada para un
  host que lleva años guardando archivos gratis.
- Animado ≤32KB → dentro del mensaje sellado (lo más privado: no sale del
  chat). Estático → comprimido como siempre. Si ningún host contesta, se
  envía quieto como antes y avisa "No pude alojarlo: lo mandé quieto".
  Al subir, avisa "Subiéndolo…" para que se vea que no se murió.
- Privacidad de los por-enlace: el mensaje sigue sellado de principio a
  fin, pero la imagen vive en el host con una dirección impredecible; solo
  la vea quien tenga el mensaje (el mismo trato que un GIF de Tenor). Los
  pequeños (≤32KB) nunca salen del chat.
- Por qué no separar el chat a otro relay: el texto del chat es diminuto y
  viaja perfecto donde está; cualquier relay pone tope de tamaño, así que
  un GIF de 2MB no cabe en NINGÚN mensaje — por eso hasta WhatsApp y
  Telegram mandan los medios por archivo/enlace, no dentro del mensaje.

**Arreglos de esta ronda — los que el log delató**
- El misterio del mensaje vacío: los stickers de WhatsApp animados viajaban
  ENTEROS dentro del mensaje (500-780KB) y los relays los rechazan
  ("event too large") — tu amigo no recibía nada. Ahora un sticker que no
  cabe en un mensaje va por enlace (alojado en envs.sh) y llega entero y
  moviéndose. Los quietos pequeños siguen yendo dentro, sellados.
- Esos eventos gigantes desataban baneos de IP en los relays ("too many
  rate-limit violations" ×1.149 en tus logs) — y con la IP bloqueada se
  caían textos y PALOMITAS. Sin eventos gigantes, sin baneos. Además el
  aviso de "escribiendo..." ahora habla cada 6 segundos, no cada 3 (los
  relays miden los eventos por minuto).
- El GIF del teclado que se enviaba DOS veces: mi reintento silencioso y el
  otro canal del teclado entregaban los dos (subió dos veces, 731KB cada
  uno). Ahora el reintento se calla si el otro canal ya entregó.
- catbox contestaba "HTTP 412" desde tu red y sus enlaces no cargaban ahí
  (por eso el GIF "se queda cargando"): ahora la cadena prueba envs.sh
  PRIMERO, que sí funciona desde redes quisquillosas.
- El botón de WhatsApp decía "no encontré la carpeta": tu WhatsApp usa la
  carpeta nueva de Android 14 (Media dentro de WhatsApp). Añadidas esas
  rutas.
- El log de importaciones ahora dice cuánto tiene el paquete al final
  ("the pack now holds N") — la próxima vez sabremos si el paquete tiene
  los 200 y es la cuadrícula la que no los pinta.

**La cola, como pediste**
- El botón cerrado es una PÍLDORA HORIZONTAL a la mitad del lado derecho —
  no en medio de la pantalla, no tapa el chat.
- Mientras haya una jam activa, ese botón aparece en TODAS las pantallas de
  la app (Casa, Biblioteca, donde sea), no solo en la de la sala.
- Al abrirse, la cola sale EN UNA VENTANA PROPIA, encima de TODO: del
  reproductor de abajo, del panel de mensajes, del dock — completa y de
  arriba abajo. Dentro siguen la cola, la escucha/integrantes y ajustes.
- El log de la jam se mudó a los AJUSTES DE LA APP, arriba del todo, con
  su peso, Exportar (archivo) y Vaciar — se ve entero.

**El log de la jam (tu idea — dejar de luchar a ciegas)**
- Todo lo que pasa dentro de la jam queda escrito al pasar: mensajes enviados
  y recibidos (tipo y peso, nunca el contenido), palomitas avisadas y
  llegadas, importaciones (cuántas entraron, cuántas ya estaban, cuántas
  ilegibles), subidas (qué host contestó y qué código si no), búsquedas de
  Tenor, GIFs que no cargan, teclados que no entregan, relays que rechazan
  o se caen.
- Está en Ajustes de la sala (dentro del cajón de la cola): "Lo que pasó en
  la jam" — dice cuánto pesa, botón Exportar (manda un ARCHIVO, no texto
  por el portapapeles que se corta) y botón Vaciar.
- Se guarda hasta 400KB (la mitad vieja se va sola), solo en tu teléfono,
  y no sale de él salvo que lo exportes.

**Escucha, integrantes y ajustes — fuera del chat**
- "N en la sala", los integrantes y los ajustes se mudaron DENTRO del cajón
  de la cola: la página de la sala es ahora toda chat, y lo demás se saca
  cuando se quiere. Así nada obstruye la conversación.
- El botón de la cola cerrada ahora es una píldora en el CENTRO de la
  pantalla (no abajo a la derecha), lejos del campo de texto y del teclado:
  el chat abierto ya no lo tapa.

**Visto por otros — el chat ahora avisa (estilo WhatsApp)**
- Tus mensajes (texto, stickers, GIFs y notas de voz) muestran ✓ cuando
  salieron y ✓✓ en color cuando alguien los tuvo en pantalla. Se marca al
  abrir la sala o al ver el final del chat, y se recuerda aunque la app se
  reinicie.

**El cajón de la cola, con sus límites**
- El cajón ya no llega hasta abajo: termina encima del reproductor y de
  los botones de Casa/Biblioteca (y encima del teclado cuando está
  abierto), y empieza debajo de la cabecera — un panel flotante y
  redondeado, no una pared de lado a lado.
- La superficie es sólida y el título nítido; el riel quedó como una
  pestañita corta en el borde derecho, con el número de canciones.

## 0a. Ronda anterior: la reforma del chat de la jam

**GIFs de verdad, sin enlaces**
- Pestaña "GIFs" en la hoja de stickers: se BUSCA en Tenor desde la propia
  app y se toca el que se quiere. Sin enlaces, sin cuenta, sin API de pago:
  se leen las mismas páginas públicas que ve el navegador, y de ahí sale la
  dirección directa del GIF. Pegar enlace sigue ahí como respaldo (y si
  pegas una página de Tenor/Giphy, se resuelve al GIF real antes de enviar).
- El teclado ya puede enviar sus stickers/GIFs de verdad: el campo acepta
  imágenes por los dos caminos que usan los teclados (commitContent del
  input connection y el receive-content del view, el moderno). Un estático
  se comprime solo; un GIF muy pesado se envía quieto y avisa con pastilla.
  Si el teclado no puede leer algo, también lo dice.

**Stickers: más vías de importación**
- "Stickers de WhatsApp": un toque lee la carpeta
  `Android/media/com.whatsapp/WhatsApp Media/WhatsApp Stickers` (Android 11
  la deja leer directamente). Si no existe, lo dice.
- "Una carpeta por su ruta": escribes la ruta a mano (p. ej.
  `/storage/emulated/0/Download/stickers`) y entran todas las imágenes —
  para MIUI, cuyo selector de carpetas no deja elegir carpetas.
- Se mantienen: importar imágenes sueltas y la carpeta por el selector del
  sistema (donde sí funcione).

**El volumen que sí cambia algo**
- La causa del "no hace nada": las voces de la jam van por el canal de
  LLAMADA del teléfono, y si ese canal está bajito (como en el de tu
  amiga), ningún slider de la app lo levantaba. Ahora, al entrar en
  llamada, el canal se sube solo hasta al menos el 70% (avisa con una
  pastilla), y "Voces que escuchas" llega hasta 300%.
- "Tu micrófono" (50–300%) se aplica a todo lo grabado; solo se nota
  cuando alguien está escuchando, pruébalo en llamada.

**La cola de la sala, a un costado**
- La cola ya no ocupa la parte de arriba de la página: vive en un cajón al
  lado derecho que se desliza, con un riel siempre visible (flechita con
  el número de canciones, como la pestaña para sacar un disco). Tocas, se
  abre; tocas de nuevo (o la página), se guarda.
- El chat subió: queda justo debajo de lo que suena, y la información de
  la sala (quién escucha, ajustes) va después — la conversación manda.

## 0b. Ronda anterior: la jam ya no te expulsa

**Con la pantalla apagada sigues dentro**
- La sala ya no dependía de la pantalla que la mostraba: al apagarse la
  pantalla (y MIUI recogiéndose la actividad), el teléfono salía de la jam
  sin darse cuenta — la música seguía, pero al encender había que unirse
  otra vez y la conversación se perdía. Ahora la sala tiene **su propia
  conexión al servicio del reproductor** y vive mientras viva el proceso.
- Mientras dura una sala hay un **servicio en primer plano** ("En la jam")
  con wake lock y Wi-Fi lock: el proceso — y con él los relays, el chat y
  la música sincronizada — no se duerme ni aunque MIUI quiera.
- **La conversación se guarda en el teléfono** (las últimas ~150 líneas por
  sala) y vuelve al unirte: ya no se pierde por un reinicio.
- **Auto-rejoin**: si el app fue matado con una sala abierta, al abrirse
  vuelve a entrar solo (si pasaron menos de 15 min y la sala sigue viva).
  Si en 90 s no contesta nadie, sale solo en silencio.

**Atribución del anfitrión (arreglado de verdad)**
- "Añadir a la cola" y "Reproducir a continuación" del anfitrión ahora SÍ
  registran que fue él/ella: antes ese camino no pasaba por la sala y no
  llevaba chip. Las de la radio siguen sin chip (nadie las puso) y las de
  los invitados siguen mostrando su nombre.
- Reproducir un álbum/play-list como anfitrión marca las canciones como
  suyas en la cola de la sala.

**GIFs que cargan**
- El enlace que comparte el navegador es la PÁGINA de Tenor/Giphy, no el
  GIF: ahora se resuelve a la dirección real del GIF antes de enviar, así
  que llega animado en todos los teléfonos. Los GIFs grandes (>96 KB, casi
  todos) ya no se quedan cargando: se descargan hasta 6 MB y, si algo falla,
  aparece "Toca para cargar" en vez de un giro eterno.

**Stickers del teclado (Gboard y compañía)**
- El cuadro de escribir ahora acepta las imágenes del teclado (commitContent):
  los stickers y GIFs que el teclado ofrecía "y la app no permitía" se
  pueden enviar. Los estáticos se comprimen solos; un GIF muy pesado se
  envía quieto (lo avisa con una pastilla).

**Paquetes de stickers enteros**
- "Importar una carpeta entera" en la hoja de stickers: elige la carpeta
  (por ejemplo la de stickers de WhatsApp en `Android/media/com.whatsapp/…`
  o la de una app de stickers) y entran todas las imágenes de golpe.

**Voces de la jam con su propio volumen**
- Junto a "Escuchar conversación" hay un botón de volúmenes: **"Voces que
  escuchas"** (0–200 %, por encima de 100 suenan más fuerte que el volumen
  de llamada del teléfono) y **"Tu micrófono"** (50–300 %) — esto último
  arregla el "te escucho pasito": por defecto tu voz sale a 150 %.
- Ajustes → Reproducción → **"Volumen del sistema"**: música, llamadas
  (donde suenan las voces de la jam), timbre y notificaciones, con sliders,
  sin salir de la app.


## 1. Radio (la que seguía canciones sin relación)

**Nuevo ajuste: Ajustes → Reproducción → Estilo de radio**
- **Parecida** (por defecto): la radio se basa SOLO en la última canción y
  nunca adelanta artistas desconocidos. Es el modo que querías: suena parecido
  a lo que pusiste.
- **Equilibrada**: como era antes (3 semillas de artistas distintos + algo de
  descubrimiento).
- **Explorar**: más abierto, se inclina por artistas que no has escuchado.

**Arreglos de fondo:**
- "Iniciar radio" ahora reemplaza la cola completa: las canciones viejas que
  tenías encoladas a mano ya no se quedan por delante de la radio nueva.
- Rotación de semillas: la radio pide también por las canciones que acaba de
  añadir, así la lista sigue creciendo y NO repite siempre "la misma
  siguiente" (antes YouTube devolvía siempre el mismo mix para la misma
  canción, para siempre).
- Pequeña variación entre tandas: la misma canción ya no produce exactamente
  la misma lista cada vez.
- Al cambiar el estilo o quedarse sin novedades, se limpia la memoria de
  semillas agotadas y se reintenta.

Nada de esto pasa por tu Debian: todo sale del teléfono, igual que antes.

## 2. Jam (Listen Together)

Sigue usando los mismos relays públicos de Nostr y el mismo protocolo — nada
de servidores propios. Los cambios:

**Cola de la sala**
- Nueva tarjeta "Cola de la sala" (debajo de la canción actual): todas las
  canciones que siguen, con su número de posición y un chip con el nombre de
  quien la añadió **a mano** (o la eligió para sonar ya). Las que entran solas
  por la radio no llevan chip: nadie las puso.
- El anfitrión (y los invitados si la sala es abierta) puede reordenar
  (subir/bajar) y quitar canciones desde ahí. Los invitados lo piden y el
  anfitrión lo aplica.
- En la cola normal del reproductor (Up next), las canciones añadidas a mano
  por la sala muestran "· lo añadió [nombre]" y el encabezado dice que estás
  escuchando juntos.

**Chat**
- "X está escribiendo…" — indicador de escritura en la isla y bajo el cuadro
  de texto.
- Stickers: botón de imagen junto al cuadro de escribir. Importas stickers
  desde cualquier app (lo que exporten como imagen/webp, o cualquier
  imagen/gif de la galería) con "Importar stickers". Los stickers viven en
  tu teléfono y viajan cifrados dentro del propio mensaje (máx. 24 KB, se
  comprimen solos). Los animados siguen animados.
- GIFs por dirección: pega el enlace de un GIF (el de compartir del
  navegador) y lo recibe y anima todo el mundo. Nota: las APIs gratuitas de
  Tenor/Giphy ya no existen sin clave, por eso es "por enlace" — si algún día
  quieres búsqueda integrada, haría falta una clave de API.
- Los stickers se ven en grande al tocarlos.

**Llamada**
- **Ya te escuchan con la pantalla apagada.** Al unirte a la llamada se
  arranca un servicio en primer plano de tipo micrófono (con su
  notificación, con botones de silenciar y colgar) y un wake lock que solo
  vive mientras dura la llamada.
- **La voz suena con el volumen de las llamadas**, no con el de la música.
  La música sigue bajándose cuando alguien habla, como estaba.

**Batería**
- El latido del anfitrión ya no repite la cola completa cada 2 s: solo viaza
  cuando cambia (los latidos normales encogen muchísimo).
- Con la música en pausa, el latido baja a cada 8 s.
- En llamada, la voz sale en trozos de ~2 s (la mitad de eventos, firmas y
  reenvíos que antes).

## Idioma

Todos los textos nuevos están en inglés (la clave del sistema de traducción)
y con su traducción al español en `es.json`. El resto de idiomas mostrarán
inglés, como siempre.

## Archivos tocados

- Radio: `AppSettings.kt` (RadioMode), `Autoplay.kt`, `QueueEngine.kt`,
  `PlaybackService.kt`, `PlayerConnection.kt`, `PlayerViewModel.kt`,
  `SettingsScreen.kt`.
- Jam: `Messages.kt`, `RoomSession.kt` (endurecido: ningún mensaje roto
  mata la escucha; log de sala, cola y voz), `Together.kt`, `Voice.kt`
  (ganancia de micro y volumen de voz), `ConnectionPlayer.kt`, `Core.kt`,
  `AndroidManifest.xml` (core).
- Nuevos: `Stickers.kt` (pack de stickers + importar carpeta/ruta y
  WhatsApp), `TogetherCallService.kt` (servicio de micrófono para la
  llamada), `TogetherRoomService.kt` (servicio que mantiene la sala viva
  con pantalla apagada), `RoomChatLog.kt` (chat persistente por sala),
  `GifLinks.kt` (resolver enlaces de Tenor/Giphy al GIF real y BUSCAR
  GIFs en Tenor sin API).
- Ronda de estabilidad (PC+Android): `Nostr.kt`/RelayPool (buffer 1024,
  log de relays y caídas), `JamLog.kt` (cap configurable: el PC sin
  límite), `desktop/…/ListenTogether.kt` (doble clic responde, clic
  derecho reacciona, chips de quién puso la canción), `desktop/…/
  RoomVoice.kt` (el hilo de voz ya no muere a los 3 s, ADTS del códec
  real, todo se loguea), `desktop/…/AnimatedGif.kt` (NUEVO: GIFs animados
  fotograma a fotograma), `desktop/…/Player.kt` (autoplay/radio/steer
  respetan la sala; lo que el anfitrión reproduce dice su nombre),
  `desktop/…/Chrome.kt` + `SongMenu.kt` (Up next y la página de cola =
  la cola de la sala; los menús de canciones van por la sala),
  `desktop/…/Shortcuts.kt` + los campos de texto (el teclado no pelea
  con escribir), `desktop/…/SettingsPage.kt` (Ajustes → Listen together:
  exportar y vaciar el log), `desktop/shim/Together.kt` (log sin límite
  + log de voz), `desktop/shim/Translations.kt` (traducciones legibles
  desde el hilo de la sala), `app/…/TogetherScreen.kt` (arrastre de cola
  de una sola agarrada; GIFs al fondo sin repetir), y el test nuevo
  `desktop/src/test/…/TogetherTest.kt` (mensajes envenenados).
- UI: `TogetherScreen.kt` (cola de sala en cajón lateral con riel, chat
  arriba, hoja de stickers con pestañas y búsqueda de GIFs, campo del
  teclado con imágenes por los dos caminos, volúmenes de voz, GIFs con
  reintento), `PlayerPanes.kt` (added-by en Up next), `SettingsScreen.kt`
  (volumen del sistema).

## Cómo compilar

Igual que siempre: abre el proyecto en Android Studio y compila. Si Android
Studio pide instalar algo del SDK (NDK 27.2, CMake), acéptalo, como en tu
build actual.
