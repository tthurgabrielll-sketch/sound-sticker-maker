#!/usr/bin/env bash
set -euo pipefail
# Usage: sign.sh unsigned.apk output.apk
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
tools="$sdk/build-tools/$(ls "$sdk/build-tools" | sort -V | tail -1)"
key="${FIRETV_KEYSTORE:-$RUNNER_TEMP/firetv-test-signing.jks}"
if [[ ! -f "$key" ]]; then
 keytool -genkeypair -keystore "$key" -storepass "${FIRETV_STOREPASS:-android}" -keypass "${FIRETV_KEYPASS:-android}" -alias "${FIRETV_ALIAS:-firetv}" -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Independent Fire TV Test"
fi
mkdir -p "$(dirname "$2")"
aligned="$(mktemp --suffix=.apk)"
"$tools/zipalign" -f -p 4 "$1" "$aligned"
"$tools/apksigner" sign --ks "$key" --ks-key-alias "${FIRETV_ALIAS:-firetv}" --ks-pass "pass:${FIRETV_STOREPASS:-android}" --key-pass "pass:${FIRETV_KEYPASS:-android}" --out "$2" "$aligned"
rm -f "$aligned"
"$tools/apksigner" verify --verbose --print-certs "$2"
"$tools/aapt2" dump badging "$2" | sed -n "1,25p"
