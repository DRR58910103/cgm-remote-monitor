#!/usr/bin/env bash
# Compila e firma l'app con il solo Android SDK (nessuna libreria esterna).
# Serve ANDROID_HOME con una "platform" 34 o successiva e i relativi build-tools, più un JDK 17+.
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Imposta ANDROID_HOME con il percorso di Android SDK}"

BT=$(ls -d "$ANDROID_HOME"/build-tools/[0-9]* | grep -v -- '-rc' | sort -V | tail -1)
# Solo piattaforme definitive (niente beta o estensioni).
JAR=$(ls -d "$ANDROID_HOME"/platforms/android-[0-9]*/android.jar | grep -E 'android-[0-9]+(\.[0-9]+)?/' | sort -V | tail -1)
# Firme che javac richiede per le espressioni lambda, assenti in android.jar.
LAMBDA=$BT/core-lambda-stubs.jar
echo "Build-tools: $BT"
echo "Piattaforma: $JAR"

CHIAVE=firma-personale.keystore
if [ ! -f "$CHIAVE" ]; then
  keytool -genkeypair -keystore "$CHIAVE" -storepass android -keypass android -alias quadrante \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Quadrante personale" >/dev/null 2>&1
fi

rm -rf costruzione && mkdir -p costruzione apk
costruisci() { # cartella, versione minima di Android, nome dell'APK, [cartelle dei sorgenti], [classi già compilate]
  local app=$1 min=$2 apk=$3 out=$PWD/costruzione/$1
  mkdir -p "$out/classi" "$out/dex"
  "$BT/aapt2" compile --dir "$app/res" -o "$out/res.zip"
  mkdir -p "$out/assets"; [ -n "${4:-}" ] || cp comune/assets/* collegamento/LICENZA-WristMirror.txt "$out/assets/"
  "$BT/aapt2" link -I "$JAR" --manifest "$app/AndroidManifest.xml" -A "$out/assets" -o "$out/base.apk" "$out/res.zip"
  javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath "$JAR:$LAMBDA" ${5:+-cp "$5"} -d "$out/classi" \
    $(find ${4:-comune collegamento "$app/src"} -name '*.java') 2> >(grep -vE "bootstrap|obsolete|suppress|warning" >&2 || true)
  "$BT/d8" --release --min-api "$min" --lib "$JAR" ${5:+--classpath "$5"} --output "$out/dex" $(find "$out/classi" -name '*.class')
  (cd "$out/dex" && zip -q -u ../base.apk classes.dex)
  "$BT/zipalign" -f 4 "$out/base.apk" "$out/allineato.apk"
  "$BT/apksigner" sign --ks "$CHIAVE" --ks-pass pass:android --key-pass pass:android \
    --out "apk/$apk" "$out/allineato.apk"
  "$BT/apksigner" verify "apk/$apk"
  echo "Pronto: apk/$apk"
}
costruisci ponte 31 Ponte-Quadrante.apk
if [ "${1:-}" = prova ]; then
  costruisci prova/finto-aaps 31 Finto-Aaps.apk "prova/finto-aaps/src/info"
  costruisci prova/finta-health 31 Finta-Health.apk "prova/finta-health/src/com"
  costruisci prova/strumento 31 Orologio-finto.apk "prova/strumento/src/it" "$PWD/costruzione/ponte/classi"
fi
rm -f apk/*.idsig
