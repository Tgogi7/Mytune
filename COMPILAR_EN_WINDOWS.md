# Cómo compilar **NepTune Relay** en Windows (Android Studio)

Esta carpeta contiene **únicamente** lo necesario para compilar la app Android (`:app`, `:core`, `:shared`, `gradle/` y el stub Java de TDLib). Se eliminaron `ios`, `web`, `desktop`, `tv`, `wear`, `site`, `docs`, `services`, tests y `.git`.

## Qué se modificó
1. `settings.gradle.kts` y `build.gradle.kts`: solo módulos Android (`:app`, `:shared`, `:core`).
2. `app/build.gradle.kts`:
   - `applicationId = "com.opentune.relay"` (se instala **al lado** del NepTune oficial sin desinstalarlo ni tocar tus datos).
   - Se desactivó el chequeo obligatorio `checkTdlibLibraries` (no hace falta compilar TDLib / Telegram).
3. `app/src/main/res/values/strings.xml`: nombre visible `NepTune Relay`.
4. `core/src/main/java/com/opentune/data/settings/AppSettings.kt`: nuevos campos persistentes `audioRelayUrl`, `audioRelayToken`, `audioRelayQuality`.
5. `core/src/main/java/com/opentune/data/innertube/StreamResolver.kt`:
   - Solo redirige **streaming de audio** (`resolve`, `resolveUpgrade`) hacia `<URL>/api/stream/<videoId>?q=<low|med|high>&token=<token>`.
   - `mediaHeadersFor(url)` no envía headers de YouTube a tu servidor.
   - `findUpgrade` y `worthExternalUpgrade` se desactivan cuando el relay está activo.
   - **Intactos:** búsquedas, portadas, letras, descargas offline (no saturan la VPN) y la Jam (*Listen Together* sobre Nostr).
6. `app/src/main/java/com/opentune/ui/settings/AudioRelayDialog.kt` (nuevo) y `SettingsScreen.kt`:
   - Opción en **Ajustes → Audio quality → Servidor puente de audio** con URL, token, selector `Low / Med / High` y botón **Probar conexión**.

---

## Paso 1: Verificar requisitos en Android Studio (Windows)
1. Copia toda esta carpeta `opentune-relay-android` a una ruta corta sin espacios ni acentos, por ejemplo `C:\dev\opentune-relay-android`.
2. Abre Android Studio → **Settings / File → Settings → Languages & Frameworks → Android SDK**:
   - **SDK Platforms:** marca **Android API 37** (`compileSdk = 37`, requerido por `InnerTubeX`). *(Activa "Show Package Details" si no aparece.)*
   - **SDK Tools:** marca:
     - **Android SDK Build-Tools 36.0.0** (o `36.x`)
     - **NDK (Side by side)** → versión **`27.2.12479018`**
     - **CMake** → versión **`3.22.1`**
     - **Android SDK Platform-Tools**
3. **Gradle JDK:** en **Settings → Build, Execution, Deployment → Build Tools → Gradle**, selecciona **JDK 21** (o *jbr-21* que trae Android Studio).

## Paso 2: Abrir y sincronizar
1. En Android Studio: **Open** → selecciona `C:\dev\opentune-relay-android`.
2. Espera a que termine el *Gradle Sync* (la primera vez descargará dependencias de Maven/JitPack).

## Paso 3: Generar el APK
- **Opción rápida (recomendada):** menú **Build → Build App Bundle(s) / APK(s) → Build APK(s)**  
  Sale en `app\build\outputs\apk\debug\`.
- **O por Terminal de Android Studio (un solo APK universal):**
  ```bat
  gradlew.bat assembleDebug -PuniversalOnly=true
  ```
  Sale en `app\build\outputs\apk\debug\app-debug.apk`.
- *(Opcional)* Si quieres `release` firmado con tu propia clave: **Build → Generate Signed App Bundle / APK → APK**, crea tu keystore y listo (no necesitas la llave oficial).

## Paso 4: Configurar en el celular
1. Instala `NepTune Relay` (no toca tu NepTune actual).
2. Ve a **Ajustes → Audio quality → Servidor puente de audio**.
3. Pega la URL de tu túnel Cloudflare y tu token (están en `/home/thegogim/music-relay/url.txt` y `token.txt`).
4. Elige `Low`, `Med` o `High`, pulsa **Probar conexión** y luego **Guardar**.
5. Si quieres volver a YouTube directo, simplemente borra la URL y guarda.

## Si sale algún error al compilar
Copia el texto exacto del error de la pestaña *Build* en Android Studio y me lo pasas para corregirlo al instante.
