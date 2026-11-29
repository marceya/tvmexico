#!/usr/bin/env bash
# Execute only on a trusted computer logged into the repository owner's GitHub account.
# Never commit, paste into chat, or upload the key/password as repository files.
set -euo pipefail
umask 077
repo="marceya/tvmexico"
for cmd in gh keytool openssl base64 tr; do command -v "$cmd" >/dev/null || { echo "Falta instalar $cmd"; exit 1; }; done
gh auth status >/dev/null
existing="$(gh secret list --repo "$repo")"
if grep -q '^MEXICOTV_' <<< "$existing"; then
  echo "Ya existen secretos de firma. No se reemplazará ninguna clave. Comprueba la configuración existente."
  exit 1
fi
dir="$HOME/.mexicotv-signing"
mkdir -p "$dir"
chmod 700 "$dir"
key="$dir/mexicotv-release.p12"
pass="$dir/password"
if [[ ! -e "$key" && ! -e "$pass" ]]; then
  openssl rand -hex 32 > "$pass"
  export MEXICOTV_LOCAL_PASSWORD="$(cat "$pass")"
  keytool -genkeypair -alias mexicotv -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Mexico TV, O=MARCELLA Software, C=MX" -storetype PKCS12 -keystore "$key" -storepass:env MEXICOTV_LOCAL_PASSWORD
elif [[ ! -f "$key" || ! -f "$pass" ]]; then
  echo "Copia local incompleta. Recupera la clave y su contraseña; no se generará otra."
  exit 1
fi
export MEXICOTV_LOCAL_PASSWORD="$(cat "$pass")"
fingerprint="$(keytool -exportcert -alias mexicotv -keystore "$key" -storepass:env MEXICOTV_LOCAL_PASSWORD | openssl dgst -sha256 -r | cut -d ' ' -f1)"
[[ "$fingerprint" =~ ^[0-9a-fA-F]{64}$ ]]
base64 < "$key" | tr -d '\r\n' | gh secret set MEXICOTV_KEYSTORE_B64 --repo "$repo"
printf '%s' "$MEXICOTV_LOCAL_PASSWORD" | gh secret set MEXICOTV_KEYSTORE_PASSWORD --repo "$repo"
printf '%s' "$fingerprint" | gh secret set MEXICOTV_CERT_SHA256 --repo "$repo"
unset MEXICOTV_LOCAL_PASSWORD
echo "Firma configurada. Conserva una copia privada y segura de $dir."
echo "Huella pública SHA-256: $fingerprint"
echo "Ejecuta Compilar APK en Actions, rama main, para publicar la primera versión con esta firma."
