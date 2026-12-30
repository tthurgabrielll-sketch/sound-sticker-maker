#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
test -n "$SDK" || { echo "ANDROID_HOME não definido"; exit 1; }
BT="${ANDROID_BUILD_TOOLS:-$(ls "$SDK/build-tools" | sort -V | tail -1)}"
TOOLS="$SDK/build-tools/$BT"
test -x "$TOOLS/zipalign"; test -x "$TOOLS/apksigner"
mkdir -p build dist
KEY="${FIRETV_KEYSTORE:-$PWD/build/test-signing.jks}"
if [[ ! -f "$KEY" ]]; then
  keytool -genkeypair -keystore "$KEY" -storepass "${FIRETV_STOREPASS:-android}" -keypass "${FIRETV_KEYPASS:-android}" -alias "${FIRETV_ALIAS:-firetv}" -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=FireTV Test Build"
fi
for app in ${FIRETV_APP:-radio internet}; do
  if [[ "$app" == radio ]]; then name=Radio; elif [[ "$app" == internet ]]; then name=Internet; else exit 1; fi
  gradle --no-daemon ":$app:assembleRelease"
  unsigned="$PWD/$app/build/outputs/apk/release/$app-release-unsigned.apk"
  test -f "$unsigned"
  "$TOOLS/zipalign" -f -p 4 "$unsigned" "build/$app-aligned.apk"
  "$TOOLS/apksigner" sign --ks "$KEY" --ks-key-alias "${FIRETV_ALIAS:-firetv}" --ks-pass "pass:${FIRETV_STOREPASS:-android}" --key-pass "pass:${FIRETV_KEYPASS:-android}" --out "dist/$name-0.3.0.apk" "build/$app-aligned.apk"
  "$TOOLS/apksigner" verify --verbose --print-certs "dist/$name-0.3.0.apk"
  "$TOOLS/aapt2" dump badging "dist/$name-0.3.0.apk" > "build/$app-badging.txt"
  sed -n '1,20p' "build/$app-badging.txt"
done
(cd dist && sha256sum *.apk > SHA256SUMS.txt)
