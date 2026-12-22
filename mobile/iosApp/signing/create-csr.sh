#!/usr/bin/env bash
# Step 1 – creates a private key and a Certificate Signing Request (CSR) for an
# "Apple Distribution" certificate. Upload the .csr at developer.apple.com →
# Certificates → "+" → Apple Distribution, then download the .cer file.
# Usage: ./create-csr.sh "Your Name" you@example.org [output-dir]
set -euo pipefail
NAME="${1:?common name required}"
EMAIL="${2:?email required}"
OUT="${3:-./ios-signing}"
mkdir -p "$OUT"
chmod 700 "$OUT"
openssl genrsa -out "$OUT/distribution.key" 2048
openssl req -new -key "$OUT/distribution.key" -out "$OUT/distribution.csr" \
  -subj "/emailAddress=${EMAIL}/CN=${NAME}/C=TR"
echo "Created $OUT/distribution.key (keep it secret) and $OUT/distribution.csr (upload to Apple)."
