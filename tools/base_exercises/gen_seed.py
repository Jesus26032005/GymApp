#!/usr/bin/env python3
"""
Genera supabase/seed_base_exercises.sql a partir del catálogo base de Kotlin
(core/engine/.../library/BaseExerciseLibrary.kt), para que las rutinas y series
sincronizadas puedan referenciar esos ejercicios (FK a public.exercise).

Uso (desde la raíz del repo):  python3 -I tools/base_exercises/gen_seed.py
Las UUID son v3 de "gymapp:" + id, igual que BaseExerciseLibrary.uuidOf().
"""
from __future__ import annotations

import hashlib
import re
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "core/engine/src/main/kotlin/com/gymapp/core/engine/library/BaseExerciseLibrary.kt"
OUT = ROOT / "supabase/seed_base_exercises.sql"

PATTERNS = {"SQUAT": "squat", "HINGE": "hinge", "LUNGE": "lunge", "HORIZONTAL_PUSH": "h_push",
            "VERTICAL_PUSH": "v_push", "HORIZONTAL_PULL": "h_pull", "VERTICAL_PULL": "v_pull",
            "CORE": "core", "ISO": "isolation"}
LEVELS = {1: "beginner", 2: "intermediate", 3: "advanced"}
POSITIONAL = ["secondary", "equipment", "contra", "skill", "timed"]
CALL = re.compile(r'ex\(\s*"(\w+)",\s*"([^"]+)",\s*(\w+),\s*(\w+),\s*setOf\(([^)]*)\)(.*?)\)(?:,\n|\n)', re.S)
ARG = re.compile(r'(\w+)\s*=\s*(setOf\([^)]*\)|emptySet\(\)|\d|true|false)|(setOf\([^)]*\)|emptySet\(\)|\d|true|false)')


def uuid_of(exercise_id: str) -> str:
    """Equivalente a java.util.UUID.nameUUIDFromBytes (MD5, versión 3)."""
    return str(uuid.UUID(bytes=hashlib.md5(f"gymapp:base:{exercise_id}".encode()).digest(), version=3))


def codes(text: str) -> list[str]:
    return [c.lower() for c in re.findall(r"[A-Z_]+", text.replace("setOf", ""))]


def parse() -> list[dict]:
    body = SRC.read_text(encoding="utf-8").split("private val ISO", 1)[1]
    rows = []
    for m in CALL.finditer(body):
        ex_id, name, pattern, mechanic, primary, rest = m.groups()
        args = {"secondary": [], "equipment": [], "contra": [], "skill": 1}
        positional = list(POSITIONAL)
        for named, nval, pval in ARG.findall(rest):
            key = named or positional[0]
            positional = [p for p in positional if p != key]
            value = nval or pval
            args[key] = int(value) if value.isdigit() else value == "true" if value in ("true", "false") else codes(value)
        rows.append({"id": ex_id, "uuid": uuid_of(ex_id), "name": name, "pattern": PATTERNS[pattern],
                     "mechanic": mechanic.lower(), "primary": codes(primary), **args})
    return rows


def sql(v: str) -> str:
    return "'" + v.replace("'", "''") + "'"


def main() -> int:
    rows = parse()
    assert len({r["id"] for r in rows}) == len(rows), "ids repetidas"
    lines = ["-- Generado por tools/base_exercises/gen_seed.py — NO editar a mano.",
             f"-- {len(rows)} ejercicios del catálogo base de la app (source = 'gymapp').", "begin;"]
    for r in rows:
        contra = "array[" + ", ".join(sql(c) for c in r["contra"]) + "]::text[]" if r["contra"] else "'{}'"
        lines.append(
            "insert into public.exercise (id, name_es, movement_pattern, mechanic, level, contraindications, source, review_status) "
            f"values ({sql(r['uuid'])}, {sql(r['name'])}, {sql(r['pattern'])}, {sql(r['mechanic'])}, "
            f"{sql(LEVELS[r['skill']])}, {contra}, 'gymapp', 'reviewed') on conflict (id) do update set "
            "name_es = excluded.name_es, movement_pattern = excluded.movement_pattern, mechanic = excluded.mechanic, "
            "level = excluded.level, contraindications = excluded.contraindications;")
        muscles = [(c, "primary") for c in r["primary"]] + [(c, "secondary") for c in r["secondary"] if c not in r["primary"]]
        for code, role in muscles:
            lines.append("insert into public.exercise_muscle (exercise_id, muscle_code, role) values "
                         f"({sql(r['uuid'])}, {sql(code)}, {sql(role)}) on conflict do nothing;")
        for code in r["equipment"]:
            lines.append("insert into public.exercise_equipment (exercise_id, equipment_code) values "
                         f"({sql(r['uuid'])}, {sql(code)}) on conflict do nothing;")
    lines.append("commit;")
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"{len(rows)} ejercicios → {OUT.relative_to(ROOT)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
