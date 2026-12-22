#!/usr/bin/env bash
# Step 2 – combines the certificate Apple issued (.cer) with the private key from step 1
# into a password protected .p12 that CI imports into a temporary keychain.
# Usage: ./make-p12.sh ios-signing/distribution.cer [output-dir]
set -euo pipefail
CER="${1:?path to the .cer downloaded from Apple}"
OUT="${2:-./ios-signing}"
read -r -s -p "Password for the .p12: " P12_PASSWORD; echo
openssl x509 -inform DER -in "$CER" -out "$OUT/distribution.pem"
# -legacy keeps the p12 readable by the macOS keychain (OpenSSL 3 defaults are not).
openssl pkcs12 -export -legacy -inkey "$OUT/distribution.key" -in "$OUT/distribution.pem" \
  -out "$OUT/distribution.p12" -passout "pass:${P12_PASSWORD}" 2>/dev/null \
  || openssl pkcs12 -export -inkey "$OUT/distribution.key" -in "$OUT/distribution.pem" \
       -out "$OUT/distribution.p12" -passout "pass:${P12_PASSWORD}"
echo "Created $OUT/distribution.p12"
