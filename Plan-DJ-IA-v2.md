# Plan del DJ — versión 2 (borrador para aprobar)

Mytune · salas de música compartida · 29 de diciembre de 2026 (actualizado tras tus respuestas)
Corrige y reemplaza al "Plan del DJ con IA" v1. Decisiones tomadas: el DJ se
llama **DJ Nep**, **no habla por voz** y **no participa en la conversación**.
El DJ sin IA (gratis, siempre disponible) queda terminado en esta ronda; la
parte de la IA tiene su propio plan en `Plan-DJ-IA-v3.md`.

## 1. Qué cambia respecto al plan anterior

| Antes (v1) | Ahora (v2) |
| --- | --- |
| Cinco modos (radio, animador, locutor, mezclador, silencioso) que encadenan la IA una y otra vez | **Una sola función**: el DJ mantiene la cola y atiende peticiones por comando. Hablar es opcional y con tope. |
| El DJ "participa de la conversación" por defecto | **No** participa salvo que el anfitrión lo encienda, y con un tope al mes. |
| Peticiones en lenguaje libre por el chat («Pon algo») | **Comandos**: un mensaje que empieza con `/` o `@` (solo al inicio) abre un comando; el chat muestra los que hay habilitados. |
| Todo el chat ve las peticiones | Un comando válido **no se envía a los demás**: se resuelve en el teléfono o va solo al anfitrión. Un comando que no existe (`/hola`) se manda como texto normal. |
| La IA elige canciones con su propio conocimiento (corta hasta 2023, sin internet) | **La IA nunca necesita conocer canciones**: la app le entrega candidatos vivos del catálogo de YouTube Music (búsqueda, radio, historial) y la IA solo elige, confirma y redacta. |
| El DJ "encadena con fundidos" | Fuera de esta versión: es una función del reproductor, no del DJ. |
| El DJ habla con voz sintetizada | **Fuera**: no se necesita; se busca música, no con quién hablar. |
| Un solo interruptor para la cola automática | **"Mantener la cola llena"**: cuando queda una canción o menos, DJ Nep pone diez más según lo último que sonó, en vez de la radio automática. |

## 2. Quién decide qué

El **anfitrión** tiene una tarjeta "El DJ" en los ajustes de la sala, con tres
interruptores:

- **El DJ** — apagado, la sala se comporta exactamente como hoy: sin tarjeta
  de DJ, sin nombre en el chat, sin comandos.
- **Colas por comando** — `/cola` añade hasta N canciones.
- **Una canción por comando** — `/cancion` busca una y confirma antes de ponerla.

Los invitados ven en su chat la lista de lo que pueden pedir (aparece encima del
campo de escribir en cuanto el mensaje empieza por `/` o `@`).

## 3. Los comandos

Un mensaje se lee como comando **solo si el primer carácter es `/` o `@`**. En
medio del texto son caracteres normales. Cada comando tiene nombre en español e
inglés.

| Comando | Qué hace | Quién lo ve |
| --- | --- | --- |
| `/ayuda`, `/help`, `/?`, `/dj` | Muestra en tu chat qué puedes pedir al DJ (o que está apagado). | Solo tú |
| `/cola <n> <descripción>` | Pide una cola de hasta 100 canciones que encajen con la descripción (artistas, género, ánimo: `/cola 10 reggaeton para bailar`). | Va solo al anfitrión |
| `/cancion <nombre o pedazo de letra>` | Pide una sola canción. Si hay dudas o es un fragmento de letra, el DJ responde **solo a ti** con 2 o 3 opciones numeradas y espera tu respuesta antes de ponerla. | Va solo al anfitrión |
| `/hola`, `/loquesea` | No es un comando: se envía a la sala como texto normal. | Todos |

Reglas de comportamiento:

- Un comando válido **nunca aparece en el chat de los demás**. En tu chat queda
  una línea tuya ("Le pediste al DJ: …") y las respuestas del DJ.
- Las respuestas del DJ para todos aparecen bajo el nombre **«DJ»**, con su
  propio avatar y color, y se pueden responder y reaccionar como cualquier línea.
- Si el DJ está apagado, `/ayuda` lo dice y no se envía nada a nadie.
- Tope: 5 peticiones pendientes por persona, una pausa de 30 s entre peticiones
  de la misma persona (ajustable por el anfitrión). Una petición no puede
  saltarse las canciones que ya están en la cola.

## 4. Cómo entra la música del DJ en la cola

Las canciones del DJ **no** son "cola automática": entran como si una persona
hubiera pulsado "reproducir siguiente", pero con su propia etiqueta.

- Van **al final**, después de todas las canciones que la gente pidió a mano.
- Cada una lleva la etiqueta **"DJ"** (igual que hoy llevan "pedida por
  Fulanito"), con el color del DJ.
- La cola automática de la radio (la que hoy se genera sola con 50–100
  canciones) **se apaga cuando el DJ está encendido**: el DJ es quien rellena,
  y solo cuando se le pide o cuando el anfitrión activa "rellenar al quedarse
  vacía". Así el aviso "la cola se vacía" deja de mentir: contará lo que el DJ
  ha puesto.

## 5. El problema de fondo: qué "cerebro" usa el DJ y cuánto cuesta

Aquí estaba el bloqueo del plan anterior. La respuesta corta: **la IA no
necesita internet ni conocer canciones, porque la app le da los candidatos**, y
hay un nivel que funciona gratis y sin conexión.

### Nivel 0 — DJ de reglas (gratis, sin red, sin cuenta)

Ya existe casi todo: la radio automática de la app sabe generar 50–100
canciones a partir de una canción semilla, la búsqueda de YouTube Music
encuentra por artista, género o título, y el historial de la sala dice qué se
ha puesto y qué se ha saltado. El DJ de reglas:

1. Lee la petición: `/cola 10 reggaeton para bailar` → 10 canciones, palabras
   clave "reggaeton", "bailar".
2. Busca en el catálogo con esas palabras (varias búsquedas: género, artistas
   típicos, listas de reproducción).
3. Filtra: nada repetido en la sesión, nada del mismo artista dos veces
   seguidas, nada bloqueado por el anfitrión.
4. Ordena: intercala artistas, pone al principio lo más popular.
5. Añade con la etiqueta "DJ".

Para `/cancion` con un fragmento de letra: busca el fragmento en YouTube Music
y en la letra de las canciones candidatas (la app ya descarga letras); con 2 o
3 resultados pregunta al que pidió. **Coste: cero. Funciona sin internet para
la IA (la música sí necesita red, como siempre).** Este nivel es el que sale en
la fase 1 y es, por sí solo, un DJ útil.

### Nivel 1 — IA que elige y redacta (opcional, con presupuesto)

> Detallado, con proveedores (LM Studio, Ollama, Gemini, Groq, OpenRouter),
> presupuesto e integración, en **`Plan-DJ-IA-v3.md`**. Resumen a continuación.

La IA no busca música: recibe **una lista de 30 candidatos** (título, artista,
de dónde salieron) más la petición, y hace tres cosas: ordenar la lista,
redactar dos o tres frases cortas y responder preguntas de confirmación.
Necesita ~1 500 tokens de entrada y ~200 de salida por intervención.

Opciones de proveedor (datos de diciembre de 2026; **verificar antes de
decidir**, cambian cada pocos meses):

| Opción | Coste | Límite | Sin red | Notas |
| --- | --- | --- | --- | --- |
| **Google Gemini API, capa gratuita** | 0 | del orden de 1 000 peticiones/día en los modelos gratuitos (algunos modelos con menos) | No | La mejor relación límite/calidad para redactar en español. Requiere clave; se guarda solo en el anfitrión |
| **Groq Cloud, capa gratuita** | 0 | límites por minuto y por día más ajustados, muy rápido | No | Buen respaldo cuando Gemini se agota |
| **OpenRouter, modelos gratuitos** | 0 | ~50 peticiones/día | No | Poco para una noche animada; sirve como tercer respaldo |
| **Modelo local en el PC (Ollama, 3–7 B)** | 0 | sin límite | **Sí** | Solo si el anfitrión es el PC; 4–8 GB de RAM. Privado: nada sale de casa |
| **La IA del teléfono (Android AICore / Gemini Nano)** | 0 | según el aparato | **Sí** | Solo en teléfonos recientes; no se puede exigir |

Lo que se recomienda: **Nivel 0 siempre; Nivel 1 apagado por defecto**. Cuando
el anfitrión lo enciende, la app pide el proveedor en este orden: el del
teléfono si existe → la clave que el anfitrión haya puesto → nada (vuelve al
DJ de reglas). Las claves viven solo en el aparato del anfitrión, nunca viajan
por la sala, y el DJ muestra en su tarjeta el gasto del mes (peticiones, no
euros, porque es cero o no funciona).

Presupuesto de intervención: por defecto el DJ **solo habla cuando se le
pide algo** (una línea por cola: "Van 10 de reggaeton, de la mano de Daddy
Yankee, Karol G y Don Omar") y una pregunta de confirmación por `/cancion`
dudoso. Eso son menos de 30 peticiones en una noche de cuatro horas: muy por
debajo de cualquier capa gratuita. Participar en la conversación (saludar a
quien entra, comentar la canción) es un interruptor aparte, apagado, con tope
de una intervención cada dos canciones y apagado automático si la sala
reacciona con aburrimiento.

### Lo que hace imposible la IA "a lo grande"

Lo que sí descarta este plan: una IA que converse todo el rato, que busque
música por su cuenta o que tenga memoria de la sala entre noches. Eso son
miles de peticiones por noche, fuera de toda capa gratuita, y además obliga a
enviar el chat completo a un tercero. El plan v1 apuntaba ahí; este no.

## 6. Arquitectura

- El DJ **vive en el teléfono (o PC) del anfitrión**. Los invitados no ejecutan
  nada: solo mandan la petición y reciben líneas.
- Protocolo (ya en el código de esta ronda):
  - `state.dj` — el estado del anfitrión lleva qué permite el DJ (`on`,
    `queue`, `song`). Un teléfono con la versión vieja lo ignora sin romperse.
  - `djreq` — petición de un invitado al anfitrión. **No se reenvía a nadie.**
  - `djsay` — línea del DJ: para toda la sala, o privada para un miembro (las
    opciones de confirmación o un "no puedo").
- Los mensajes viajan cifrados con la llave de la sala, igual que el resto.
- En el código: `DjCommands` (lectura de `/` y `@`), `DjSettings` (los tres
  interruptores), `DjBrain` (la interfaz que decide qué canciones añadir),
  `RoomSession.djAdd()` (añadir con etiqueta "DJ"), `djLine()` / `djPrivate()`
  (hablar). Falta implementar `DjBrain` en cada app (Android y PC): es la fase 1.

## 7. Fases

| Fase | Qué | Días | Entregable |
| --- | --- | --- | --- |
| **1. DJ de reglas** | `DjBrain` con búsqueda + filtros + orden; `/cola` y `/cancion`; confirmación por opciones; la radio automática se apaga con el DJ encendido y el aviso de "cola vacía" cuenta lo del DJ. Android y PC. | 3–4 | Una sala real: alguien pide `/cola 10 …` y las canciones entran con etiqueta DJ, al final |
| **2. Interfaz** | Avatar y color del DJ en el chat; la tarjeta del DJ con las opciones; el historial de peticiones; el tope por persona. | 2 | El DJ se ve como uno más, con su estilo |
| **3. IA de redacción (opcional)** | Ver `Plan-DJ-IA-v3.md`: un solo cliente para todos los proveedores, envoltura sobre el DJ de reglas, presupuesto por sala. | 3–6 | El DJ redacta con ingenio; si no hay IA, nadie lo echa de menos |

Cada fase termina con una APK + PC compilados y probados en una sala real de
dos teléfonos, con la app anterior en uno de ellos (compatibilidad).

## 8. Lo que ya está hecho (ronda del 29/12)

- **DJ Nep funciona sin IA**: `/cola N …` busca en el catálogo, evita lo que
  la sala ya puso, intercala artistas y añade con la etiqueta "DJ Nep" al
  final de la cola; `/cancion …` añade la canción si es clara o responde solo
  al que pidió con opciones numeradas (`/cancion 2`); con "Mantener la cola
  llena" encendido, rellena solo cuando queda una canción o menos.
- Comandos `/` y `@` solo al inicio; `/hola` se manda como texto normal; los
  comandos válidos no llegan a los demás; la lista de comandos aparece
  encima del campo de escribir.
- Tarjeta "El DJ" en los ajustes de la sala (anfitrión), Android y PC: DJ,
  colas por comando, una canción por comando, mantener la cola llena.
- Las líneas del DJ entran bajo «DJ Nep».
- Un test de la sala (anfitrión + invitado en memoria) comprueba el camino
  completo: el comando sale del invitado, no aparece como chat, las
  canciones entran con la etiqueta y la respuesta vuelve.

## 9. Decisiones tomadas

1. El DJ de reglas queda listo y siempre encendible; la IA vendrá después
   (`Plan-DJ-IA-v3.md`).
2. Soporte para varios proveedores: LM Studio, Ollama, Gemini, Groq, OpenRouter.
3. Participar en la conversación: fuera por ahora.
4. Nombre: **DJ Nep**.
