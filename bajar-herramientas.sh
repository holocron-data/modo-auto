#!/bin/zsh
# Baja el compilador a ./herramientas (no instala nada en la Mac). ~390 MB de descarga.
# Java: Eclipse Temurin 17 (adoptium.net). Android: SDK oficial (dl.google.com); al bajarlo aceptás su licencia.
set -euo pipefail
cd "${0:A:h}"
mkdir -p herramientas && cd herramientas
G=https://dl.google.com/android/repository
curl -fL -o jdk.tgz https://api.adoptium.net/v3/binary/latest/17/ga/mac/aarch64/jdk/hotspot/normal/eclipse
curl -fL -o plataforma.zip $G/platform-34-ext7_r03.zip
curl -fL -o build-tools.zip $G/build-tools_r34-macosx.zip
curl -fL -o platform-tools.zip $G/platform-tools_r37.0.4-darwin.zip
mkdir -p jdk plataforma build-tools
tar xzf jdk.tgz -C jdk --strip-components 1
unzip -qo plataforma.zip -d plataforma
unzip -qo build-tools.zip -d build-tools
unzip -qo platform-tools.zip

# MediaPipe, de Google: la alerta de sueño. ~35 MB.
M=https://dl.google.com/android/maven2/com/google; C=https://repo1.maven.org/maven2/com/google
mkdir -p mediapipe/jar mediapipe/so/lib/arm64-v8a
curl -fL -o core.aar $M/mediapipe/tasks-core/1.5.0/tasks-core-1.5.0.aar
curl -fL -o vision.aar $M/mediapipe/tasks-vision/1.5.0/tasks-vision-1.5.0.aar
curl -fL -o litert.aar $M/ai/edge/litert/litert/2.4.2/litert-2.4.2.aar
curl -fL -o ../assets/pose_landmarker_lite.task https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_lite/float16/1/pose_landmarker_lite.task
for j in flogger/flogger/0.6/flogger-0.6 flogger/flogger-system-backend/0.6/flogger-system-backend-0.6 \
  guava/guava/27.0.1-android/guava-27.0.1-android protobuf/protobuf-javalite/4.26.1/protobuf-javalite-4.26.1; do
  curl -fL -o mediapipe/jar/${j:t}.jar $C/$j.jar
done
unzip -p core.aar classes.jar > mediapipe/jar/tasks-core.jar
unzip -p vision.aar classes.jar > mediapipe/jar/tasks-vision.jar
unzip -qoj core.aar 'jni/arm64-v8a/*' -d mediapipe/so/lib/arm64-v8a
unzip -qoj litert.aar jni/arm64-v8a/libLiteRt.so -d mediapipe/so/lib/arm64-v8a
# Sin estadísticas de uso para Google: se reemplaza quien las manda.
L=com/google/mediapipe/tasks/core/logging; J=jdk/Contents/Home/bin; mkdir -p mudo
$J/javac -encoding UTF-8 -source 8 -target 8 -proc:none -nowarn -cp "mediapipe/jar/tasks-core.jar:$(echo plataforma/*/android.jar)" \
  -d mudo ../mediapipe-mudo/TasksStatsLoggerFactory.java
zip -qd mediapipe/jar/tasks-core.jar "$L/RemoteLoggingClient*" "$L/TasksStatsProtoLogger*" "$L/TasksStatsLoggerFactory*"
$J/jar uf mediapipe/jar/tasks-core.jar -C mudo $L
rm -rf mudo core.aar vision.aar litert.aar mediapipe/libs.zip

rm -f jdk.tgz plataforma.zip build-tools.zip platform-tools.zip
echo "Herramientas listas."
