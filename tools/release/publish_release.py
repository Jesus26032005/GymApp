#!/usr/bin/env python3
"""Registra una versión publicada en la tabla app_release de Supabase.

Lo ejecuta el workflow de releases después de subir el APK a GitHub Releases, para que las
apps no vean la versión hasta que el archivo existe. Necesita la service_role key, que vive
solo en los secretos de GitHub: nunca en el APK ni en el repositorio.

Notas de la versión: el mensaje del tag anotado. Una línea «[obligatoria]» marca la versión
como mínima soportada (las anteriores deben actualizar); sin ella se mantiene el mínimo vigente.

Uso:
  SUPABASE_URL=... SUPABASE_SERVICE_ROLE_KEY=... \
  publish_release.py --version 1.2.3 --apk-url URL --sha256 HEX --notes-file notas.md [--dry-run]
"""
import argparse
import json
import os
import re
import sys
import urllib.error
import urllib.request

MANDATORY_MARK = "[obligatoria]"
VERSION_RE = re.compile(r"^(\d+)\.(\d+)\.(\d+)$")
SHA256_RE = re.compile(r"^[0-9a-f]{64}$")


def version_code(version: str) -> int:
    """Igual que app/build.gradle.kts: mayor·10000 + menor·100 + parche."""
    m = VERSION_RE.match(version)
    if not m:
        raise ValueError(f"versión no válida (se espera X.Y.Z): {version!r}")
    major, minor, patch = map(int, m.groups())
    if minor >= 100 or patch >= 100 or major >= 2100:
        raise ValueError("menor y parche deben ser < 100 y mayor < 2100")
    return major * 10_000 + minor * 100 + patch


def parse_notes(text: str) -> tuple[str, bool]:
    """Devuelve (changelog sin la marca, si es obligatoria)."""
    lines = text.replace("\r\n", "\n").split("\n")
    mandatory = any(line.strip().lower() == MANDATORY_MARK for line in lines)
    kept = [line for line in lines if line.strip().lower() != MANDATORY_MARK]
    return "\n".join(kept).strip(), mandatory


def build_row(version: str, apk_url: str, sha256: str, changelog: str, mandatory: bool, previous_min: int | None) -> dict:
    code = version_code(version)
    if not apk_url.startswith("https://"):
        raise ValueError("apk_url debe ser https")
    if not SHA256_RE.match(sha256):
        raise ValueError("sha256 debe ser hexadecimal de 64 caracteres en minúsculas")
    min_supported = code if mandatory else min(previous_min or 1, code)
    return {
        "version_code": code,
        "version_name": version,
        "min_supported_code": min_supported,
        "apk_url": apk_url,
        "sha256": sha256,
        "changelog_es": changelog or None,
    }


def _request(method: str, url: str, key: str, body: dict | None = None) -> bytes:
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("apikey", key)
    req.add_header("Authorization", f"Bearer {key}")
    req.add_header("Content-Type", "application/json")
    if method == "POST":
        req.add_header("Prefer", "return=minimal")
    with urllib.request.urlopen(req, timeout=30) as resp:
        return resp.read()


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--version", required=True)
    parser.add_argument("--apk-url", required=True)
    parser.add_argument("--sha256", required=True)
    parser.add_argument("--notes-file", required=True)
    parser.add_argument("--dry-run", action="store_true", help="muestra la fila sin escribir")
    args = parser.parse_args()

    with open(args.notes_file, encoding="utf-8") as f:
        changelog, mandatory = parse_notes(f.read())

    base = os.environ.get("SUPABASE_URL", "").rstrip("/")
    key = os.environ.get("SUPABASE_SERVICE_ROLE_KEY", "")
    previous_min = None
    if base and key:
        latest = json.loads(_request("GET", f"{base}/rest/v1/app_release?select=min_supported_code&order=version_code.desc&limit=1", key))
        previous_min = latest[0]["min_supported_code"] if latest else None
    elif not args.dry_run:
        print("Faltan SUPABASE_URL o SUPABASE_SERVICE_ROLE_KEY", file=sys.stderr)
        return 2

    row = build_row(args.version, args.apk_url, args.sha256, changelog, mandatory, previous_min)
    if args.dry_run:
        print(json.dumps(row, ensure_ascii=False, indent=2))
        return 0
    try:
        _request("POST", f"{base}/rest/v1/app_release", key, row)
    except urllib.error.HTTPError as e:
        # No se imprime la petición: lleva la clave en las cabeceras
        print(f"Supabase rechazó la fila ({e.code}): {e.read().decode(errors='replace')[:500]}", file=sys.stderr)
        return 1
    print(f"Registrada {row['version_name']} (code {row['version_code']}, mínimo {row['min_supported_code']})")
    return 0


if __name__ == "__main__":
    sys.exit(main())
