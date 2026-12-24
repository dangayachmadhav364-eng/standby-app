#!/usr/bin/env bash
set -euo pipefail

# Generates a persistent release keystore OUTSIDE your Git repository
# and prints the exact gh CLI commands to store the 4 GitHub Actions secrets.

KEYSTORE_DIR="${HOME}/lume-signing"
KEYSTORE_PATH="${KEYSTORE_DIR}/lume-release.jks"
KEY_ALIAS="lume-release"

mkdir -p "$KEYSTORE_DIR"
chmod 700 "$KEYSTORE_DIR"

if [ -f "$KEYSTORE_PATH" ]; then
  echo "Keystore already exists at $KEYSTORE_PATH — delete or move it first if you truly want to regenerate."
  exit 1
fi

read -rsp "Enter new keystore password (min 8 chars): " STORE_PASS
echo
read -rsp "Confirm keystore password: " STORE_PASS_2
echo
if [ "$STORE_PASS" != "$STORE_PASS_2" ] || [ "${#STORE_PASS}" -lt 8 ]; then
  echo "Passwords did not match or were shorter than 8 characters."
  exit 1
fi

keytool -genkeypair \
  -v \
  -keystore "$KEYSTORE_PATH" \
  -storetype PKCS12 \
  -keyalg RSA \
  -keysize 4096 \
  -validity 9125 \
  -alias "$KEY_ALIAS" \
  -storepass "$STORE_PASS" \
  -keypass "$STORE_PASS" \
  -dname "CN=Lume Release, O=Lume, C=IN"

chmod 600 "$KEYSTORE_PATH"
echo
echo "Keystore created at: $KEYSTORE_PATH"
echo "Back up this file safely! Losing it means future updates cannot upgrade in-place."
echo
echo "Now upload the 4 secrets to GitHub (requires 'gh auth login'):"
echo "  base64 -w 0 \"$KEYSTORE_PATH\" | gh secret set LUME_KEYSTORE_BASE64"
echo "  printf '%s' 'YOUR_PASSWORD' | gh secret set LUME_KEYSTORE_PASSWORD"
echo "  printf '%s' '$KEY_ALIAS' | gh secret set LUME_KEY_ALIAS"
echo "  printf '%s' 'YOUR_PASSWORD' | gh secret set LUME_KEY_PASSWORD"
