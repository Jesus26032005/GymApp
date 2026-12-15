#!/usr/bin/env python3
"""
Importa el catálogo de ejercicios de wger (https://wger.de, datos CC-BY-SA)
y genera supabase/seed_exercises.sql para GymApp.

Uso (desde la raíz del repo):
    python3 -I tools/wger_import/import_wger.py            # descarga (con caché) y genera el SQL
    python3 -I tools/wger_import/import_wger.py --offline  # usa solo la caché local

Solo usa la biblioteca estándar. Las respuestas se guardan en tools/wger_import/.cache/
para no repetir peticiones al servidor de wger.

Cada ejercicio queda con review_status = 'pending': el patrón de movimiento y la
mecánica se asignan con heurísticas y deben revisarse antes del lanzamiento.
"""
from __future__ import annotations

import argparse
import hashlib
import html
import json
import re
import sys
import time
import urllib.request
from pathlib import Path

API = "https://wger.de/api/v2/"
USER_AGENT = "GymApp-catalog-import/0.1 (+https://wger.de)"
ROOT = Path(__file__).resolve().parents[2]
CACHE = Path(__file__).resolve().parent / ".cache"
OUT = ROOT / "supabase" / "seed_exercises.sql"

# ---------- Mapeos wger -> códigos de GymApp ----------
# El orden importa: "biceps femoris" debe evaluarse antes que "biceps".
MUSCLE_RULES: list[tuple[tuple[str, ...], str]] = [
    (("biceps femoris", "hamstring"), "hamstrings"),
    (("pectoralis", "chest"), "chest"),
    (("latissimus", "trapezius", "rhomboid", "teres", "erector", "lats", "back"), "back"),
    (("deltoid", "shoulder"), "shoulders"),
    (("biceps", "brachialis"), "biceps"),
    (("triceps",), "triceps"),
    (("brachioradialis", "forearm"), "forearms"),
    (("quadriceps", "quads"), "quads"),
    (("gluteus", "glute"), "glutes"),
    (("gastrocnemius", "soleus", "calves", "calf"), "calves"),
    (("rectus abdominis", "obliquus", "oblique", "abs", "serratus"), "abs"),
]

EQUIPMENT_RULES: list[tuple[tuple[str, ...], str]] = [
    (("sz-bar", "barbell"), "barbell"),
    (("dumbbell",), "dumbbell"),
    (("kettlebell",), "kettlebell"),
    (("pull-up", "pull up"), "pull_up_bar"),
    (("bench",), "bench"),
    (("band",), "bands"),
    (("cable",), "cable"),
    (("machine",), "machine"),
    (("bodyweight", "gym mat", "none"), "bodyweight"),
]

# Palabras clave del nombre (EN/ES) -> patrón de movimiento
PATTERN_KEYWORDS: list[tuple[tuple[str, ...], str]] = [
    (("lunge", "zancada", "split squat", "step up", "step-up"), "lunge"),
    (("squat", "sentadilla", "leg press", "prensa"), "squat"),
    (("deadlift", "peso muerto", "hip thrust", "good morning", "romanian", "glute bridge"), "hinge"),
    (("pull-up", "pull up", "chin-up", "chin up", "pulldown", "pull down", "dominada", "jalón", "jalon"), "v_pull"),
    (("row", "remo"), "h_pull"),
    (("overhead press", "shoulder press", "military press", "press militar", "arnold"), "v_push"),
    (("bench press", "push-up", "push up", "flexiones", "press de banca", "chest press", "dip", "fondos"), "h_push"),
    (("plank", "plancha", "crunch", "sit-up", "sit up", "abdominal"), "core"),
]

# Patrón por defecto según el músculo primario
PATTERN_BY_MUSCLE = {
    "chest": "h_push", "shoulders": "v_push", "back": "h_pull", "quads": "squat",
    "hamstrings": "hinge", "glutes": "hinge", "abs": "core",
    "biceps": "isolation", "triceps": "isolation", "forearms": "isolation", "calves": "isolation",
}

COMPOUND_PATTERNS = {"squat", "hinge", "lunge", "h_push", "v_push", "h_pull", "v_pull"}


def map_by_rules(text: str, rules) -> str | None:
    t = text.lower()
    for keywords, code in rules:
        if any(k in t for k in keywords):
            return code
    return None


# ---------- Descarga con caché ----------
def fetch(url: str, offline: bool) -> dict:
    CACHE.mkdir(parents=True, exist_ok=True)
    cached = CACHE / (hashlib.sha256(url.encode()).hexdigest()[:24] + ".json")
    if cached.exists():
        return json.loads(cached.read_text(encoding="utf-8"))
    if offline:
        sys.exit(f"Sin caché para {url}. Ejecuta sin --offline.")
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT, "Accept": "application/json"})
    with urllib.request.urlopen(req, timeout=60) as resp:
        data = json.loads(resp.read().decode("utf-8"))
    cached.write_text(json.dumps(data), encoding="utf-8")
    time.sleep(0.5)  # cortesía con el servidor de wger
    return data


def fetch_all(endpoint: str, offline: bool, extra: str = "") -> list[dict]:
    results, url = [], f"{API}{endpoint}/?limit=100{extra}"
    while url:
        page = fetch(url, offline)
        results.extend(page.get("results", []))
        url = page.get("next")
    return results


# ---------- Transformación ----------
TAG_RE = re.compile(r"<[^>]+>")


def clean_html(text: str | None) -> str | None:
    if not text:
        return None
    out = html.unescape(TAG_RE.sub(" ", text))
    out = re.sub(r"\s+", " ", out).strip()
    return out or None


def sql(value) -> str:
    if value is None:
        return "null"
    if isinstance(value, bool):
        return "true" if value else "false"
    if isinstance(value, (int, float)):
        return str(value)
    return "'" + str(value).replace("'", "''") + "'"


def muscle_codes(items: list[dict]) -> list[str]:
    codes = []
    for m in items or []:
        code = map_by_rules(f"{m.get('name', '')} {m.get('name_en', '')}", MUSCLE_RULES)
        if code and code not in codes:
            codes.append(code)
    return codes


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--offline", action="store_true", help="usar solo la caché local")
    args = parser.parse_args()

    languages = {lang["short_name"]: lang["id"] for lang in fetch_all("language", args.offline)}
    es_id, en_id = languages.get("es"), languages.get("en")
    if es_id is None or en_id is None:
        sys.exit("wger no devolvió los idiomas es/en; revisa la API.")

    exercises = fetch_all("exerciseinfo", args.offline)
    rows, skipped_no_muscle, skipped_no_name, english_only = [], 0, 0, 0

    for ex in exercises:
        translations = ex.get("translations") or ex.get("exercises") or []
        by_lang = {t.get("language"): t for t in translations}
        es, en = by_lang.get(es_id), by_lang.get(en_id)
        name_en = (en or {}).get("name", "").strip() or None
        name_es = (es or {}).get("name", "").strip() or None
        if not name_es and not name_en:
            skipped_no_name += 1
            continue
        if not name_es:
            english_only += 1

        primary = muscle_codes(ex.get("muscles"))
        secondary = [c for c in muscle_codes(ex.get("muscles_secondary")) if c not in primary]
        if not primary:
            skipped_no_muscle += 1
            continue

        names = f"{name_en or ''} {name_es or ''}"
        pattern = map_by_rules(names, PATTERN_KEYWORDS) or PATTERN_BY_MUSCLE.get(primary[0], "unclassified")
        mechanic = "compound" if pattern in COMPOUND_PATTERNS and len(primary) + len(secondary) >= 2 else "isolation"
        equipment = []
        for eq in ex.get("equipment") or []:
            code = map_by_rules(eq.get("name", ""), EQUIPMENT_RULES)
            if code and code not in equipment:
                equipment.append(code)
        lic = ex.get("license") or {}

        rows.append({
            "id": ex["uuid"],
            "wger_id": ex["id"],
            "name_es": name_es or name_en,
            "name_en": name_en,
            "description_es": clean_html((es or {}).get("description")),
            "pattern": pattern,
            "mechanic": mechanic,
            "license": lic.get("short_name") if isinstance(lic, dict) else None,
            "license_author": ex.get("license_author") or (es or en or {}).get("license_author"),
            "primary": primary,
            "secondary": secondary,
            "equipment": equipment or ["bodyweight"],
        })

    rows.sort(key=lambda r: r["name_es"].lower())
    lines = [
        "-- Generado por tools/wger_import/import_wger.py — NO editar a mano.",
        "-- Fuente: wger.de (CC-BY-SA). Atribución obligatoria en la pantalla \"Acerca de\".",
        f"-- {len(rows)} ejercicios · {english_only} solo con nombre en inglés (traducir en revisión).",
        "begin;",
    ]
    for r in rows:
        lines.append(
            "insert into public.exercise (id, wger_id, name_es, name_en, description_es, movement_pattern, mechanic, "
            "source, license, license_author, review_status) values ("
            f"{sql(r['id'])}, {r['wger_id']}, {sql(r['name_es'])}, {sql(r['name_en'])}, {sql(r['description_es'])}, "
            f"{sql(r['pattern'])}, {sql(r['mechanic'])}, 'wger', {sql(r['license'])}, {sql(r['license_author'])}, 'pending') "
            "on conflict (wger_id) do update set name_es = excluded.name_es, name_en = excluded.name_en, "
            "description_es = excluded.description_es, license = excluded.license, license_author = excluded.license_author;"
        )
        for role, codes in (("primary", r["primary"]), ("secondary", r["secondary"])):
            for code in codes:
                lines.append(
                    "insert into public.exercise_muscle (exercise_id, muscle_code, role) values "
                    f"({sql(r['id'])}, {sql(code)}, {sql(role)}) on conflict do nothing;"
                )
        for code in r["equipment"]:
            lines.append(
                "insert into public.exercise_equipment (exercise_id, equipment_code) values "
                f"({sql(r['id'])}, {sql(code)}) on conflict do nothing;"
            )
    lines.append("commit;")
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8")

    print(f"Ejercicios en wger: {len(exercises)}")
    print(f"Exportados: {len(rows)} → {OUT.relative_to(ROOT)}")
    print(f"Omitidos sin músculo reconocible: {skipped_no_muscle} · sin nombre: {skipped_no_name}")
    print(f"Solo con nombre en inglés: {english_only}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
