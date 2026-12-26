# NepTune Relay · Actualización de radio y Jam

Cambios sobre tu proyecto, listos para compilar en Android Studio.
Todo verificado: el proyecto compila completo (APK debug incluido, con el
código nativo de core). Abre la carpeta en Android Studio y compila como
siempre; nada de tu configuración del servidor Debian cambia.

## 0. NUEVO en esta versión: la jam ya no te expulsa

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
- Jam: `Messages.kt`, `RoomSession.kt`, `Together.kt`, `Voice.kt`,
  `ConnectionPlayer.kt`, `Core.kt`, `AndroidManifest.xml` (core).
- Nuevos: `Stickers.kt` (pack de stickers), `TogetherCallService.kt`
  (servicio de micrófono para la llamada), `TogetherRoomService.kt`
  (servicio que mantiene la sala viva con pantalla apagada),
  `RoomChatLog.kt` (chat persistente por sala), `GifLinks.kt`
  (resolver enlaces de Tenor/Giphy al GIF real).
- UI: `TogetherScreen.kt` (cola de sala, typing, stickers, chat, campo del
  teclado con imágenes, volúmenes de voz, GIFs con reintento),
  `PlayerPanes.kt` (added-by en Up next), `SettingsScreen.kt` (volumen del
  sistema).

## Cómo compilar

Igual que siempre: abre el proyecto en Android Studio y compila. Si Android
Studio pide instalar algo del SDK (NDK 27.2, CMake), acéptalo, como en tu
build actual.
