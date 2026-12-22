#!/usr/bin/env bash
# Creates the release keystore for the Android app and stores it as GitHub Actions secrets.
# Keep the keystore safe: every future update must be signed with the same key.
# Usage: ./create-keystore.sh [keystore-path]
set -euo pipefail
KS="${1:-./atok-release.jks}"
read -r -s -p "Keystore password (min. 6 chars): " PASS; echo
keytool -genkeypair -v -keystore "$KS" -storetype PKCS12 -alias atok -keyalg RSA -keysize 3072 \
  -validity 10000 -storepass "$PASS" -keypass "$PASS" -dname "CN=ATOK PoC, O=ATOK, C=TR"
if command -v gh >/dev/null; then
  gh secret set ANDROID_KEYSTORE_BASE64 --body "$(base64 < "$KS" | tr -d '\n')"
  gh secret set ANDROID_KEYSTORE_PASSWORD --body "$PASS"
  echo "Secrets ANDROID_KEYSTORE_BASE64 and ANDROID_KEYSTORE_PASSWORD saved."
fi
