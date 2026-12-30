# Entorno de compilación Mytune — tarjeta de preparación

> **Actualizado el 29/12/2026.** Cambios de esta ronda: todo el montaje (JDK,
> SDK de Android, licencias, paquetes) está en un solo script,
> `setup_env.sh` (se entrega aparte): se lanza en segundo plano y en ~1,5 minutos (medido el 29/12 en la ronda 3: JDK 10 s, SDK 1 min)
> deja el entorno listo. Gradle se lanza con `gw.sh <tarea>` (también aparte),
> que ya lleva las banderas de abajo. Los tests del escritorio son **182** hoy (ronda 4).
> Los procesos lanzados con `nohup … &` desde la shell **mueren al cerrarse la
> shell**: lo que deba seguir corriendo se lanza con el modo "en segundo plano"
> de la herramienta, no con `&`.

> **Para qué es este documento:** la próxima vez que haya que verificar el proyecto
> Mytune (compilar y probar antes de entregar), este archivo se le pasa a la IA al
> empezar, para que monte el entorno de una sola pasada, sin descubrir de nuevo
> qué descargar. Está escrito con lo que COSTÓ descubrir la primera vez.

## Qué hay que tener ANTES de tocar el repo

| Pieza | Por qué | Cómo quedó montado (Linux sandbox) |
| --- | --- | --- |
| **JDK 21 COMPLETO (con `javac`)** | El sandbox trae solo un JRE 21: configura, pero `:shared` exige un toolchain con compilador (`JAVA_COMPILER`) y falla con *"Toolchain installation does not provide the required capabilities"*. | Descargar el JDK de Adoptium (Temurin 21) y descomprimirlo a **`/home/z/my-project/jdk`**. Verificar: `./jdk/bin/javac -version` → `javac 21.x`. |
| **SDK de Android** | Aunque solo se compile el escritorio, Gradle configura TODOS los módulos y `:core`/`:app` son Android: sin SDK falla en la configuración con *"SDK location not found"*. | `cmdline-tools` de Google → aceptar licencias → instalar los paquetes de abajo. Quedó en **`/home/z/my-project/android-sdk`**. |
| **Gradle 8.13** | Lo baja solo el `gradlew` del repo la primera vez (~130 MB). | Usar `GRADLE_USER_HOME=/home/z/my-project/gradle-home` para que las cachés sobrevivan entre mensajes (fuera de ahí, el sandbox las borra). |

### Paquetes exactos del SDK de Android

```
sdkmanager "platforms;android-37.0" "build-tools;36.0.0" "platform-tools" "ndk;27.2.12479018"
```

- **OJO 1:** el paquete se llama `platforms;android-37.0` (con `.0`) — pedir
  `android-37` a secas dice *"Failed to find package"*.
- **OJO 2:** aceptar licencias antes: `yes | sdkmanager --licenses`.
- Tamaño total del SDK: ~2,5 GB (el NDK 27.2 es casi todo). El de CMake NO hizo
  falta bajarlo a mano.
- Fuente del cmdline-tools:
  `https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip`
  (descomprimir en `<sdk>/cmdline-tools/latest`).

### `local.properties` (NO va en el zip — es de cada máquina)

```
sdk.dir=/home/z/my-project/android-sdk
```

- Se crea en la raíz del repo SOLO para compilar aquí. El zip de entrega nunca lo
  incluye (en el Windows del usuario lo crea Android Studio solo).

## Cómo se verifica (los tres mandos, en este orden)

Con `cd` en la raíz del repo y con esto siempre delante:

```
GRADLE_USER_HOME=/home/z/my-project/gradle-home JAVA_HOME=/home/z/my-project/jdk
```

Los dos scripts (`setup_env.sh`, `gw.sh`) se guardan en
`/home/z/my-project/scripts/` y se lanzan así:

```
bash /home/z/my-project/scripts/setup_env.sh          # una sola vez
/home/z/my-project/scripts/gw.sh :desktop:compileKotlin   # ya lleva las banderas
```

1. **Compila el escritorio** (~2 min tras calentar):
   `./gradlew :desktop:compileKotlin`
2. **Tests del escritorio** (~2–3 min; incluye la sala real anfitrión+invitado y
   el test de mensajes envenenados):
   `./gradlew :desktop:test`
3. **Compila el Android** (~9 min la primera vez, ~4 después; Kotlin de la app):
   `./gradlew :app:compileDebugKotlin`

### Si el sandbox recicló a mitad de sesión (avisos de esta ronda)

- **"Could not read workspace metadata …/transforms/…/metadata.bin"**: cachés de
  transforms corruptas por el reciclado. Se arregla con
  `rm -rf /home/z/my-project/gradle-home/caches/8.13/transforms` y relanzar
  (Gradle las regenera solas; ~2 min más).
- **El `:desktop:test` muere con "Could not find or load main class
  worker.org.gradle.process.internal.worker.GradleWorkerMain"**: el worker de
  tests de Gradle no forkea en ALGUNAS instancias del sandbox (en otras corrió
  bien la ronda anterior). Parche de esta ronda, sin pelearse con Gradle:
  1. Sacar el classpath de tests con una tarea (init script Groovy
     `scripts/init-testcp.gradle` registrado como `printTestCp`, en
     `/home/z/my-project/scripts/`):
     `./gradlew --init-script /home/z/my-project/scripts/init-testcp.gradle :desktop:printTestCp`
     → guarda el bloque `TESTCP_START…TESTCP_END` en `testcp.txt`.
  2. Correr la suite DIRECTO con JUnit 4 (los 182 tests, mismos resultados):
     `scripts/run-tests-direct.sh` (usa `testcp.txt`, `org.junit.runner.JUnitCore`,
     y las mismas propiedades del task: `-Dopentune.vault=memory -Dopentune.audio=null
     -Dopentune.learn=memory -Dopentune.live=false`). Sale `OK (182 tests)`.
- **"Compile without Kotlin daemon"** (un aviso RMI del daemon de Kotlin): cae
  al compilador en proceso y SIGUE SOLO — normal aquí, no es un fallo.

### Banderas que en este sandbox hacen falta

```
./gradlew -Dorg.gradle.jvmargs="-Xmx2048m -Dfile.encoding=UTF-8" --no-daemon <tarea>
```

- El `-Xmx2048m` rebaja el `-Xmx4096m` de `gradle.properties` porque el sandbox
  solo tiene 4 GB de RAM (el `gradle.properties` del repo NO se toca: en el
  Windows del usuario va con su 4096 de siempre).
- `chmod +x gradlew` la primera vez (git puede traerlo sin permisos).
- Añadir `-Djava.io.tmpdir=/home/z/my-project/gtmp` a los jvmargs y
  `TMPDIR=/home/z/my-project/gtmp` al entorno aparta los temporales del worker
  de un /tmp caprichoso.

## Tiempos y tamaños medidos (sandbox de 2 CPU / 4 GB)

| Paso | Primera vez | Después (caché caliente) |
| --- | --- | --- |
| Descarga de Gradle 8.13 | ~2 min | 0 |
| Dependencias (Compose, javacv/ffmpeg, AGP…) | ~4 min | 0 |
| `:desktop:compileKotlin` | ~2 min | ~45 s |
| `:desktop:test` | ~2,5 min | ~30 s (solo TogetherTest) |
| `:app:compileDebugKotlin` | ~9 min | ~4 min |

- Disco que ocupa todo: **JDK ~0,7 GB + SDK ~2,5 GB + Gradle-home ~2 GB ≈ 5,2 GB**
  (dejar 6 GB libres antes de empezar).
- El compilador de Kotlin puede quejarce una vez con un error de RMI del daemon
  ("Compile without Kotlin daemon") y seguir solo: es normal aquí, no es un
  fallo del proyecto.

## Qué NO hace falta aquí

- MinGW/compilador C: en Linux ya está `cc` — el audio nativo (`otaudio`) compila
  solo. (En Windows haría falta MinGW, pero para VERIFICAR la compilación aquí
  no: sin él el escritorio compila igual y suena por Java Sound.)
- Emulador, dispositivo o APK firmada: la verificación es compilación + tests
  unitarios; la prueba con aparatos reales es del usuario.
- Cuenta de Google, claves de API, red de relays: los tests montan la sala en
  memoria, nada sale a internet.

## El zip de entrega (qué contiene y qué no)

- Contiene el repo COMPLETO listo para extraer en la raíz del proyecto del
  usuario: `app/`, `core/`, `shared/`, `desktop/`, `tv/`, `wear/`, `ios/`,
  `web/`, `site/`, `services/`, `usage-api/`, `docs/`, `scripts/`, `.github/`,
  `third_party/`, `examples/`, `fastlane/`, `distribution/`, los `*.md`, los
  PDF y los ajustes de raíz.
- NUNCA contiene: `.git/`, `local.properties`, `build/` de ningún módulo,
  `.gradle/` ni las herramientas de este entorno.
- Extraer en la raíz del proyecto (sobrescribir) y compilar como siempre.

## Checklist de verificación antes de entregar

1. `chmod +x gradlew` (si toca).
2. `local.properties` con el `sdk.dir`.
3. `:desktop:compileKotlin` verde.
4. `:desktop:test` verde (182 tests; los de red viva saltan solos).
5. `:app:compileDebugKotlin` verde.
6. `CAMBIOS.md` con la ronda nueva escrita.
7. Zip sin `.git`/`build`/`local.properties`; el doc de entorno APARTE.

### Nota de la ronda 3 (29/12)

- Los scripts de esta ronda están en `scripts/setup_env.sh` y `scripts/gw.sh` del zip. El de
  montaje acepta `SKIP_NDK=1` si falta disco (con 5 GB libres entró completo).
- `gw.sh` lleva ya `-Djava.io.tmpdir` y `TMPDIR`; no hace falta ponerlas a mano.
- Tiempos medidos con caché fría en un sandbox de 2 CPU / 8 GB: compilar escritorio + Android
  la primera vez ~5 min (dependencias incluidas); después, escritorio ~2 min, `:desktop:test`
  ~1,5 min, Android ~3,5 min.

### Nota de la ronda 4 (29/12)

- `SettingsShots` (en `desktop/src/test`) dibuja cada panel de ajustes del PC en un PNG sin
  pantalla, con `-Dopentune.shots=<carpeta>`. Sirvió para VER el solapamiento de "Listen
  together" y confirmar el arreglo. Ahora también dibuja el grupo LISTEN. La imagen se puede
  leer con un modelo de visión desde la shell (`z-ai vision`).
- Los scripts `setup_env.sh` y `gw.sh` son SOLO para la IA en el sandbox: montan JDK y SDK y
  lanzan Gradle con las banderas de abajo. El usuario de Windows no los necesita para nada
  (pueden ignorarse o borrarse del zip).
