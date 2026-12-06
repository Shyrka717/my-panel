#!/usr/bin/env bash
# Offline license tool (ECDSA P-256), kept OUTSIDE the app and the repo secrets.
#   ./license-keygen.sh init            -> creates private.pem, prints OBHOD_LICENSE_PUBKEY
#   ./license-keygen.sh issue <DEVICE>  -> prints a license key for the device id shown in the app
set -euo pipefail
KEY="${OBHOD_PRIVATE_KEY:-private.pem}"

norm() { echo "$1" | tr -d ' -' | tr '[:lower:]' '[:upper:]'; }

case "${1:-}" in
  init)
    [ -f "$KEY" ] && { echo "$KEY already exists, refusing to overwrite" >&2; exit 1; }
    openssl ecparam -name prime256v1 -genkey -noout -out "$KEY"
    chmod 600 "$KEY"
    pub=$(openssl ec -in "$KEY" -pubout -outform DER 2>/dev/null | base64 | tr -d '\n')
    echo "Private key saved to $KEY (keep it offline)."
    echo "Put this into GitHub Actions secrets:"
    echo "OBHOD_LICENSE_PUBKEY=$pub"
    ;;
  issue)
    dev=$(norm "${2:?usage: issue <DEVICE_ID>}")
    sig=$(printf '%s' "$dev" | openssl dgst -sha256 -sign "$KEY" -binary | base64 | tr -d '\n')
    echo "License key for device $dev:"
    echo "$sig"
    ;;
  *)
    echo "usage: $0 init | issue <DEVICE_ID>" >&2
    exit 1
    ;;
esac
