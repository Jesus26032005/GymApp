#!/usr/bin/env bash
# Crea la clave de firma de GymApp (RSA 4096, válida 30 años) FUERA del repositorio.
# keytool pide la contraseña y tus datos de forma interactiva: no quedan en el historial.
#
# IMPORTANTE: guarda una copia del archivo .jks y de la contraseña en dos sitios seguros
# (p. ej. tu gestor de contraseñas y un disco externo). Si se pierden, nadie que tenga
# GymApp instalada podrá actualizarla: habría que desinstalar y perder los datos locales.
#
# Uso: tools/release/create_keystore.sh [ruta.jks]   (por defecto ~/gymapp-release.jks)
set -euo pipefail

out="${1:-$HOME/gymapp-release.jks}"
repo="$(cd "$(dirname "$0")/../.." && pwd)"
case "$(cd "$(dirname "$out")" && pwd)/" in
  "$repo"/*) echo "No crees la clave dentro del repositorio ($repo)." >&2; exit 1 ;;
esac
[ -e "$out" ] && { echo "Ya existe $out: no se sobrescribe." >&2; exit 1; }

keytool="${JAVA_HOME:+$JAVA_HOME/bin/}keytool"
"$keytool" -genkeypair -v -keystore "$out" -storetype PKCS12 -alias gymapp \
  -keyalg RSA -keysize 4096 -validity 10950
chmod 600 "$out"

echo
echo "Huella SHA-256 del certificado (secreto RELEASE_CERT_SHA256, sin dos puntos y en minúsculas):"
"$keytool" -list -v -keystore "$out" -alias gymapp | sed -n 's/^.*SHA256: //p' | tr -d ':' | tr 'A-F' 'a-f'
echo
echo "Para el secreto RELEASE_KEYSTORE_BASE64 (cópialo y bórralo del portapapeles después):"
echo "  base64 -w0 \"$out\""
