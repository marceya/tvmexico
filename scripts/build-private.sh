#!/usr/bin/env bash
# Run locally only. Do not publish this APK, the input JSON, or the signing key.
set -euo pipefail
umask 077
if [[ $# != 1 ]]; then echo "Uso: bash scripts/build-private.sh /ruta/privada/cuentas.json"; exit 2; fi
[[ -f "$1" ]] || { echo "Archivo no disponible"; exit 2; }
: "${MEXICOTV_KEYSTORE_PATH:?Configura la ruta de tu clave privada de firma}"
: "${MEXICOTV_KEYSTORE_PASSWORD:?Configura la contraseña de la clave privada}"
root="$(cd "$(dirname "$0")/.." && pwd)"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
cp "$1" "$tmp/private-accounts.json"
export MEXICOTV_PRIVATE_ASSETS_DIR="$tmp"
cd "$root"
gradle :app:assembleRelease --no-daemon
dest="$HOME/.mexicotv-private"
mkdir -p "$dest";chmod 700 "$dest"
cp app/build/outputs/apk/release/app-release.apk "$dest/MexicoTV-Private.apk"
chmod 600 "$dest/MexicoTV-Private.apk"
rm -rf app/build
echo "APK personal: $dest/MexicoTV-Private.apk"
echo "Las credenciales precargadas pueden extraerse del APK: no lo compartas."
