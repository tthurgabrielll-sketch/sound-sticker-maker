#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -z "$SDK" ]]; then echo "ANDROID_HOME não definido"; exit 1; fi
PLATFORM="${ANDROID_PLATFORM:-android-35}"
JAR="$SDK/platforms/$PLATFORM/android.jar"
BT="${ANDROID_BUILD_TOOLS:-$(ls "$SDK/build-tools" | sort -V | tail -1)}"
TOOLS="$SDK/build-tools/$BT"
test -f "$JAR"; test -x "$TOOLS/aapt2"; test -x "$TOOLS/d8"
rm -rf build dist; mkdir -p build dist
KEY="${FIRETV_KEYSTORE:-$PWD/build/test-signing.jks}"
if [[ ! -f "$KEY" ]]; then
  echo "ATENÇÃO: chave de teste temporária. Não é adequada para atualizações futuras."
  keytool -genkeypair -keystore "$KEY" -storepass "${FIRETV_STOREPASS:-android}" -keypass "${FIRETV_KEYPASS:-android}" -alias "${FIRETV_ALIAS:-firetv}" -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=FireTV Test Build"
fi
for app in ${FIRETV_APP:-radio internet}; do
  if [[ "$app" == radio ]]; then name=Radio; version=0.2.0; target=35; elif [[ "$app" == internet ]]; then name=Internet; version=0.2.0; target=35; else exit 1; fi
  w="$PWD/build/$app"; mkdir -p "$w/gen" "$w/classes" "$w/dex"
  "$TOOLS/aapt2" compile --dir "$app/res" -o "$w/resources.zip"
  "$TOOLS/aapt2" link -I "$JAR" --manifest "$app/AndroidManifest.xml" --java "$w/gen" --min-sdk-version 25 --target-sdk-version "$target" -o "$w/base.apk" "$w/resources.zip"
  find common/src "$app/src" "$w/gen" -name '*.java' > "$w/sources.txt"
  javac -encoding UTF-8 -source 8 -target 8 -classpath "$JAR" -d "$w/classes" @"$w/sources.txt"
  find "$w/classes" -name '*.class' -print > "$w/classes.txt"
  "$TOOLS/d8" --min-api 25 --lib "$JAR" --output "$w/dex" @"$w/classes.txt"
  cp "$w/base.apk" "$w/unsigned.apk"
  (cd "$w/dex" && zip -q "$w/unsigned.apk" classes*.dex)
  "$TOOLS/zipalign" -f -p 4 "$w/unsigned.apk" "$w/aligned.apk"
  "$TOOLS/apksigner" sign --ks "$KEY" --ks-key-alias "${FIRETV_ALIAS:-firetv}" --ks-pass "pass:${FIRETV_STOREPASS:-android}" --key-pass "pass:${FIRETV_KEYPASS:-android}" --out "dist/$name-$version.apk" "$w/aligned.apk"
  "$TOOLS/apksigner" verify --verbose --print-certs "dist/$name-$version.apk"
  "$TOOLS/aapt2" dump badging "dist/$name-$version.apk" | head -15 || true
done
(cd dist && sha256sum *.apk > SHA256SUMS.txt)
