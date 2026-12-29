# Plan del DJ con IA — versión 3 (solo la parte de la IA)

Mytune · 29 de diciembre de 2026 · reemplaza la sección 5 y la fase 4 del
plan v2. Las decisiones ya tomadas: **sin voz**, **sin participar en la
conversación**, el DJ se llama **DJ Nep**, y el DJ sin IA (gratis, siempre
disponible) queda terminado en esta ronda. Este plan describe únicamente lo
que se suma cuando se enciende la IA.

## 1. Qué suma la IA y qué no

| La IA sí | La IA no |
| --- | --- |
| Entiende una petición escrita como se habla ("algo chill para estudiar", "puro vallenato viejo") y la convierte en búsquedas concretas | Busca canciones por su cuenta: los candidatos siempre los trae la app del catálogo vivo |
| Ordena una lista de candidatos con criterio (energía, variedad, adecuación) | Aporta canciones que no estén en el catálogo |
| Redacta las líneas del DJ (2 o 3 frases, con estilo) | Habla por voz |
| Responde la confirmación de `/cancion` cuando hay varias opciones parecidas | Lee el chat ni participa en la conversación |
| Puede explicar por qué una petición no dio resultado y proponer otra | Tiene memoria entre noches |

La IA **nunca necesita internet para conocer música**: recibe una lista de
candidatos (título, artista, duración) y la petición, y devuelve una decisión.
Su conocimiento del mundo solo sirve para el lenguaje y el estilo.

## 2. Dónde vive y cómo se enciende

- La IA vive **solo en el aparato del anfitrión** (el DJ es del anfitrión;
  los invitados no ejecutan nada).
- La tarjeta "El DJ" gana un cuarto interruptor: **"Ingenio con IA"**
  (apagado por defecto). Debajo, el proveedor.
- Sin IA o sin proveedor que responda, el DJ sigue funcionando igual (es el
  DJ de reglas). La IA es una capa encima, nunca un requisito.

## 3. Proveedores: una sola forma de hablarles

Todos los proveedores se usan por la **misma interfaz** (el formato
"OpenAI-compatible": dirección base, modelo y clave opcional). Así se
soportan varios sin escribir uno por uno:

| Proveedor | Dirección base | Modelo (ejemplo) | Clave | Dónde corre |
| --- | --- | --- | --- | --- |
| **LM Studio** (tu caso) | `http://127.0.0.1:1234/v1` | el que tengas cargado | no | Tu PC |
| **Ollama** | `http://127.0.0.1:11434/v1` | `llama3.1`, `qwen2.5`, `gemma2`… | no | Tu PC |
| **Google Gemini** (OpenAI-compatible) | `https://generativelanguage.googleapis.com/v1beta/openai/` | `gemini-2.x-flash` | sí (Google AI Studio) | Google |
| **Groq** | `https://api.groq.com/openai/v1` | `llama-3.x-70b` | sí | Groq |
| **OpenRouter** | `https://openrouter.ai/api/v1` | modelos gratuitos | sí | OpenRouter |

En la app: Ajustes → Listen together → DJ → "Ingenio con IA": un menú con
estos cinco (y "Otro" para escribir una dirección), el nombre del modelo y la
clave cuando haga falta. La clave se guarda **solo en el aparato del
anfitrión**, sellada como las demás contraseñas de la app, y nunca viaja por
la sala.

Lo que ya existe y se aprovecha: el anfitrión es el PC cuando quieres un
modelo local (LM Studio u Ollama), y el teléfono cuando quieres Gemini.

## 4. Cuándo se llama a la IA (y cuándo no)

Para que el gasto sea previsible, la IA se llama **solo en tres momentos**,
y siempre con un presupuesto por sala:

1. **Al pedir una cola** (`/cola …`): una llamada. Recibe la petición y 40
   candidatos del catálogo; devuelve qué 10 van, en qué orden, y una línea
   para el chat.
2. **Al confirmar una canción** (`/cancion …` con dudas): una llamada. Recibe
   la petición y 3–8 candidatos; elige el más probable o responde con opciones.
3. **Al rellenar la cola** (se quedó vacía): **sin IA** — el DJ de reglas lo
   hace gratis con la radio de lo último que sonó. La IA no interviene aquí
   para que una sala vacía no cueste nada.

Presupuesto por defecto: **60 llamadas por sala y 300 por día** (ajustable).
Al llegar al tope, el DJ sigue con reglas y lo dice en su tarjeta. Una sala
de cuatro horas con gente pidiendo queda muy por debajo.

Tamaño de cada llamada: ~1 500 tokens de entrada, ~300 de salida. Con las
capas gratuitas de diciembre de 2026 (del orden de 50–1 000 peticiones/día
según el proveedor) el DJ cabe; los números concretos cambian cada pocos
meses y hay que mirarlos antes de activar uno.

## 5. Qué ve la IA (privacidad)

La IA recibe: la petición tal como se escribió, el nombre visible de quien
la pidió, y la lista de candidatos. **No recibe** el historial del chat, ni
los nombres de los demás miembros, ni nada de otros contextos de la app.
Con un modelo local (LM Studio, Ollama) nada sale de tu casa.

## 6. Cómo se integra en el código

- Hoy: `DjNep` (reglas) implementa `DjBrain`. Mañana: `AiDjNep` envuelve a
  `DjNep`: le pide los candidatos, le pasa la decisión a la IA si está
  encendida y responde, y si la IA falla o se agota, deja que `DjNep`
  decida como hoy. El protocolo de la sala no cambia en nada.
- El cliente de IA es un archivo pequeño (`DjAi`) con una función:
  `decide(petición, candidatos): Decisión` usando `Http.client` de la app,
  con 15 s de tiempo máximo y reintento cero (una IA lenta no frena la sala).
- Un test con un servidor falso comprueba que la decisión de la IA entra en
  la cola con la etiqueta DJ Nep y que, si el servidor no responde, el DJ de
  reglas responde igual.

## 7. Fases

| Fase | Qué | Días |
| --- | --- | --- |
| 4a | Cliente OpenAI-compatible, ajustes del proveedor, envoltura sobre `DjNep`, presupuesto. Probado con LM Studio. | 2–3 |
| 4b | Prompts afinados (español, estilo DJ Nep), interpretación de peticiones libres en búsquedas. | 2 |
| 4c | Prueba con Gemini y Groq; la tarjeta muestra el gasto del día. | 1 |

## 8. Riesgos

- **Límites que cambian**: por eso el DJ nunca depende de la IA; si el
  proveedor se agota o cambia de condiciones, la sala no lo nota.
- **Latencia**: una llamada lenta (5–15 s) se nota en `/cancion`; se avisa
  ("DJ Nep está pensando…") y hay tope de 15 s.
- **Modelos locales que no caben**: en un PC con 8 GB o menos, un modelo de
  3–7 B va bien para redactar y ordenar; no hace falta más.
