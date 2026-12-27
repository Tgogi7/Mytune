# Mytune para PC (Windows, macOS y Linux)

La app de escritorio del proyecto — la misma de música del oficial, con
TODO nuestro mundo del jam encima: el chat completo (reacciones,
respuestas, escribiendo, leídos), los stickers, los GIFs, las notas y
llamadas de voz, la cola arrastrable y el proxy Debian. Habla el mismo
protocolo que el teléfono: un móvil y un PC en la misma sala se oyen,
se leen y se arrastran la cola entre ellos.

Dónde vive: `desktop/` (la app), `desktop/src/shim/` (los puentes que
usan los ficheros compartidos del core en un PC), y la lista de lo que
se comparte está al principio de `desktop/build.gradle.kts`.

## Probarla en tu PC (sin instalar nada)

Requisito: Java 17 o más nuevo (Windows: instálalo de adoptium.net, la
versión «Temurin 21 LTS» va perfecta).

Abre una terminal en esta carpeta (Android Studio trae una: pestaña
Terminal) y ejecuta:

    gradlew :desktop:run

La primera vez tarda un rato (descarga dependencias), después abre la
ventana de NepTune Classic. La sala está en el lateral, en «Listen
together» — crea una sala o pega el código de una amiga y todo anda
como en el móvil. Para parar: cierra la ventana.

En macOS/Linux es igual: `./gradlew :desktop:run`.

## El instalador de Windows (setup.exe y msi, sin compilar nada)

El repositorio trae la automatización del oficial (`.github/workflows/
desktop-release.yml`): al subir una ETIQUETA de versión a tu GitHub, sus
máquinas Windows compilan y publican `Mytune-Classic-v…-windows-x64-
setup.exe` y el `.msi` como release, descargables de tu propio repo.
Gratis, sin certificados, sin Windows delante.

Cómo se dispara (desde Android Studio o la web de GitHub):

    git tag v1.2.0-myrtune1
    git push origin main --tags

Y en GitHub → Actions se ve la rueda girar; al terminar, en Releases
están el instalador, el msi y el portable. Nota: el instalador del
oficial se llama «NepTune Classic»; el nuestro puede renombrarse a
«Mytune Classic» cambiando `packageName` (y dándole un `upgradeUuid`
nuevo, para no pisar instalaciones del oficial) en
`desktop/build.gradle.kts`.

## Compilar en un Windows propio (opcional)

Con Java 17+ y el compilador MinGW (viene con MSYS2: `pacman -S mingw-w64-x86_64-gcc`):

    gradlew :desktop:packageDistributionForCurrentOS

El instalador queda en `desktop/build/compose/binaries/main/app/`.
Sin MinGW también compila y suena (por Java Sound); MinGW es para el
motor nativo de audio y los controles del sistema (SMTC).

## Qué se verificó en esta ronda

- `gradlew :desktop:compileKotlin` — sin errores.
- `gradlew :desktop:test` — 175 tests, 0 fallos (22 saltados a
  propósito: son los de red en vivo).
- El Android sigue siendo el tuyo exacto: `app/` y `core/` idénticos a
  tu GitHub; la APK debug compila en el monorepo igual que antes.
