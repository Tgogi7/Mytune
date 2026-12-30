#!/usr/bin/env bash
# Lanza una tarea Gradle del repo Mytune con las banderas que este sandbox necesita.
# Uso: gw.sh :desktop:compileKotlin
ROOT=/home/z/my-project
export GRADLE_USER_HOME=$ROOT/gradle-home
export JAVA_HOME=$ROOT/jdk
export PATH="$JAVA_HOME/bin:$PATH"
export TMPDIR=$ROOT/gtmp
mkdir -p "$TMPDIR"
cd "$ROOT/Mytune" || exit 1
exec ./gradlew -Dorg.gradle.jvmargs="-Xmx2048m -Dfile.encoding=UTF-8 -Djava.io.tmpdir=$ROOT/gtmp" --no-daemon "$@"
