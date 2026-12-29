#!/bin/zsh
# Genera modo-auto.apk. Necesita ./herramientas (ver bajar-herramientas.sh).
set -euo pipefail
cd "${0:A:h}"
export JAVA_HOME="$PWD/herramientas/jdk/Contents/Home"
export PATH="$JAVA_HOME/bin:$PATH"
BT=$(echo herramientas/build-tools/*(/)); JAR=$(echo herramientas/plataforma/*/android.jar)
[[ -f res/values/personal.xml ]] || cp personal.ejemplo.xml res/values/personal.xml
rm -rf armado && mkdir -p armado/clases armado/dex
"$BT/aapt2" compile --dir res -o armado/res.zip
"$BT/aapt2" link -I "$JAR" -A assets --manifest AndroidManifest.xml --java armado/gen -o armado/base.apk armado/res.zip
MP=herramientas/mediapipe; LIBS=($MP/jar/*.jar)
javac -encoding UTF-8 -source 8 -target 8 -Xlint:all,-options,-classfile,-processing -proc:none -cp "${(j.:.)LIBS}" -bootclasspath "$JAR:$BT/core-lambda-stubs.jar" -d armado/clases src/**/*.java armado/gen/**/*.java
# Las bibliotecas no cambian: se convierten una sola vez.
[[ -f $MP/libs.zip ]] || "$BT/d8" --release --min-api 28 --lib "$JAR" --output $MP/libs.zip $LIBS
"$BT/d8" --release --min-api 28 --lib "$JAR" --classpath $MP/jar/tasks-core.jar --classpath $MP/jar/tasks-vision.jar --output armado/dex armado/clases/**/*.class
unzip -oq $MP/libs.zip -d armado/libs
n=2; for d in armado/libs/*.dex; do mv $d armado/dex/classes$n.dex; n=$((n+1)); done
(cd armado/dex && zip -q ../base.apk *.dex)
(cd $MP/so && zip -q -0 -r "$OLDPWD/armado/base.apk" lib)
"$BT/zipalign" -f -p 4 armado/base.apk armado/alineado.apk
# La clave se crea una sola vez: si se pierde, hay que desinstalar la app antes de actualizarla.
[[ -f clave-local.jks ]] || keytool -genkeypair -keystore clave-local.jks -storepass modoauto -alias corsa \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Modo auto Corsa"
"$BT/apksigner" sign --ks clave-local.jks --ks-pass pass:modoauto --out modo-auto.apk armado/alineado.apk
"$BT/apksigner" verify modo-auto.apk
ls -lh modo-auto.apk
