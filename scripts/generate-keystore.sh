#!/usr/bin/env bash
# Generates the local release keystore. Never commit the generated file or its password.
set -euo pipefail
cd "$(dirname "$0")/.."

KEYSTORE="${1:-keystore/release.jks}"
if [ -f "$KEYSTORE" ]; then
  echo "error: $KEYSTORE already exists; refusing to overwrite" >&2
  exit 1
fi
if ! command -v keytool >/dev/null 2>&1; then
  echo "error: keytool is not on PATH (install a JDK)" >&2
  exit 1
fi

PASS="${KEYSTORE_PASS:-}"
if [ -z "$PASS" ]; then
  read -r -s -p "New keystore password: " PASS
  echo
fi
if [ -z "$PASS" ]; then
  echo "error: password must not be empty" >&2
  exit 1
fi

mkdir -p "$(dirname "$KEYSTORE")"
keytool -genkeypair -v \
  -keystore "$KEYSTORE" -storetype PKCS12 \
  -alias release -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass "$PASS" -keypass "$PASS" \
  -dname "CN=GreenCharge, OU=GreenCharge, O=GreenCharge, L=Local, ST=Local, C=CN"
chmod 600 "$KEYSTORE" 2>/dev/null || true
echo "Created: $KEYSTORE"
echo "Export KEYSTORE_PASS (or put it in .env) before running ./build.sh."
