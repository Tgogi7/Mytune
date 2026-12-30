#!/usr/bin/env bash
# Monta el entorno de compilación de Mytune (JDK 21 + SDK de Android). Se lanza una sola vez.
set -u
ROOT=/home/z/my-project
JDK=$ROOT/jdk
SDK=$ROOT/android-sdk
mkdir -p "$ROOT" "$ROOT/gtmp" "$ROOT/scripts"

log() { echo "[$(date +%H:%M:%S)] $*"; }

# --- JDK 21 con javac (el del sandbox es solo un JRE) ---
if [ -x "$JDK/bin/javac" ]; then
  log "JDK ya está: $("$JDK/bin/javac" -version 2>&1)"
else
  log "descargando JDK 21 (Temurin)…"
  mkdir -p "$ROOT/dl"
  curl -fsSL --retry 3 -o "$ROOT/dl/jdk.tar.gz" \
    "https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jdk/hotspot/normal/eclipse?project=jdk" || { log "FALLO JDK"; exit 1; }
  rm -rf "$ROOT/dl/jdkx" && mkdir -p "$ROOT/dl/jdkx"
  tar -xzf "$ROOT/dl/jdk.tar.gz" -C "$ROOT/dl/jdkx"
  rm -rf "$JDK" && mv "$ROOT/dl/jdkx"/jdk-21* "$JDK"
  rm -rf "$ROOT/dl/jdkx" "$ROOT/dl/jdk.tar.gz"
  log "JDK listo: $("$JDK/bin/javac" -version 2>&1)"
fi

# --- SDK de Android ---
if [ -d "$SDK/cmdline-tools/latest" ]; then
  log "cmdline-tools ya están"
else
  log "descargando cmdline-tools…"
  mkdir -p "$ROOT/dl/ctl"
  curl -fsSL --retry 3 -o "$ROOT/dl/ctl.zip" \
    "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip" || { log "FALLO cmdline-tools"; exit 1; }
  unzip -q -o "$ROOT/dl/ctl.zip" -d "$ROOT/dl/ctl"
  mkdir -p "$SDK/cmdline-tools"
  rm -rf "$SDK/cmdline-tools/latest"
  mv "$ROOT/dl/ctl/cmdline-tools" "$SDK/cmdline-tools/latest"
  rm -rf "$ROOT/dl/ctl" "$ROOT/dl/ctl.zip"
fi

export JAVA_HOME=$JDK
export PATH="$JDK/bin:$PATH"
SDKM="$SDK/cmdline-tools/latest/bin/sdkmanager"
log "aceptando licencias…"
yes | "$SDKM" --sdk_root="$SDK" --licenses >/dev/null 2>&1

PK=("platform-tools" "platforms;android-37.0" "build-tools;36.0.0")
if [ "${SKIP_NDK:-0}" != "1" ]; then PK+=("ndk;27.2.12479018"); fi
log "instalando paquetes del SDK (esto tarda)…"
for p in "${PK[@]}"; do
  if "$SDKM" --sdk_root="$SDK" --list_installed 2>/dev/null | grep -q "^$p"; then log "ya está $p"; continue; fi
  log "instalando $p"
  yes | "$SDKM" --sdk_root="$SDK" "$p" >/dev/null 2>&1 || log "AVISO: no se pudo instalar $p"
done

# --- local.properties del repo ---
REPO=${1:-$ROOT/Mytune}
if [ -d "$REPO" ]; then
  printf 'sdk.dir=%s\n' "$SDK" > "$REPO/local.properties"
  chmod +x "$REPO/gradlew" 2>/dev/null
  log "local.properties escrito en $REPO"
fi
log "FIN. Disco:"; df -h "$ROOT" | tail -1
