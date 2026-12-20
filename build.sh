#!/usr/bin/env bash
# GreenCharge APK build (no Gradle).
#
# Requires: JDK 8+, Android build-tools (aapt, d8, zipalign, apksigner), zip,
#           a platform android.jar (API 29) and a local signing keystore.
# Optional environment:
#   ANDROID_JAR     path to android.jar
#   KEYSTORE        path to keystore (default: keystore/release.jks)
#   KEY_ALIAS       key alias (default: release)
#   KEYSTORE_PASS   keystore password (can also live in local .env)
#   KEY_PASS        key password (defaults to KEYSTORE_PASS)
#   OUT             output APK (default: build/GreenCharge-1.0.0.apk)
#   COPY_TO         copy the signed APK to this path afterwards
set -euo pipefail
cd "$(dirname "$0")"

if [ -f .env ]; then
  set -a
  # shellcheck disable=SC1091
  . ./.env
  set +a
fi

ANDROID_JAR="${ANDROID_JAR:-${ANDROID_HOME:-$HOME/Android/Sdk}/platforms/android-29/android.jar}"
KEYSTORE="${KEYSTORE:-keystore/release.jks}"
KEY_ALIAS="${KEY_ALIAS:-release}"
OUT="${OUT:-build/GreenCharge-1.0.0.apk}"
KEY_PASS="${KEY_PASS:-${KEYSTORE_PASS:-}}"
LAMBDA_STUBS="${LAMBDA_STUBS:-$(dirname "$(command -v d8 2>/dev/null || echo ./d8)")/core-lambda-stubs.jar}"

if [ -z "${KEYSTORE_PASS:-}" ]; then
  echo "error: KEYSTORE_PASS is not set (see BUILDING.md)" >&2
  exit 1
fi
if [ ! -f "$ANDROID_JAR" ]; then
  echo "error: android.jar not found: $ANDROID_JAR" >&2
  exit 1
fi
if [ ! -f "$KEYSTORE" ]; then
  echo "error: keystore not found: $KEYSTORE" >&2
  exit 1
fi
for tool in aapt javac d8 zipalign apksigner zip; do
  if ! command -v "$tool" >/dev/null 2>&1; then
    echo "error: '$tool' is not on PATH (add build-tools to PATH)" >&2
    exit 1
  fi
done

echo "[1/6] generating R.java"
rm -rf build
mkdir -p build/gen build/classes build/dex "$(dirname "$OUT")"
aapt package -f -m -J build/gen \
  -M app/AndroidManifest.xml \
  -S app/res \
  -I "$ANDROID_JAR"

echo "[2/6] compiling Java"
mapfile -t SOURCES < <(find app/src build/gen -name '*.java' | sort)
javac -source 8 -target 8 -encoding UTF-8 -Xlint:-options \
  -bootclasspath "$ANDROID_JAR" -classpath "$ANDROID_JAR:$LAMBDA_STUBS" \
  -d build/classes "${SOURCES[@]}"

echo "[3/6] dexing"
mapfile -t CLASSES < <(find build/classes -name '*.class' | sort)
d8 -JXmx1G --release --min-api 26 --lib "$ANDROID_JAR" \
  --output build/dex "${CLASSES[@]}"

echo "[4/6] packaging"
aapt package -f -M app/AndroidManifest.xml \
  -S app/res -I "$ANDROID_JAR" -F build/app.unsigned.apk
cp build/dex/classes.dex build/classes.dex
(cd build && zip -q -u app.unsigned.apk classes.dex)

echo "[5/6] aligning and signing"
zipalign -f -p 4 build/app.unsigned.apk build/app.aligned.apk
apksigner sign --ks "$KEYSTORE" --ks-key-alias "$KEY_ALIAS" \
  --ks-pass "pass:$KEYSTORE_PASS" --key-pass "pass:$KEY_PASS" \
  --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --out "$OUT" build/app.aligned.apk
apksigner verify --verbose "$OUT" >/dev/null

echo "[6/6] done"
if [ -n "${COPY_TO:-}" ]; then
  mkdir -p "$(dirname "$COPY_TO")"
  cp "$OUT" "$COPY_TO"
  ls -lh "$OUT" "$COPY_TO"
else
  ls -lh "$OUT"
fi
echo "OK: $OUT"
