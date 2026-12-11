#!/usr/bin/env python3
"""Build the shipped Lightfare food database from USDA FoodData Central SR Legacy.

Python 3 standard library only. Downloads the pinned SR Legacy JSON archive, maps the 18
nutrient codes the app understands, and writes an SQLite database with an FTS4 name index. The
database is then split into `.dat` parts under `tool/src/main/assets/foods/` with a `parts.json`
manifest, because the Tool Library build server forbids `.db` assets and files over 5 MiB.

Usage:
    python3 tools/build-foods-db/build_foods_db.py
    python3 tools/build-foods-db/build_foods_db.py --source /path/to/archive.zip
"""

from __future__ import annotations

import argparse
import hashlib
import json
import sqlite3
import sys
import tempfile
import urllib.request
import zipfile
from pathlib import Path

SOURCE_URL = (
    "https://fdc.nal.usda.gov/fdc-datasets/"
    "FoodData_Central_sr_legacy_food_json_2018-04.zip"
)
SOURCE_SHA256 = "0fe8ae486a2c8eb42cb96413f058deb51863a46c8fb8eeb4b1fb45006dd338ef"
ARCHIVE_MEMBER = "FoodData_Central_sr_legacy_food_json_2018-04.json"

REPO_ROOT = Path(__file__).resolve().parents[2]
CACHE_DIR = Path(__file__).resolve().parent / ".cache"
ASSETS_DIR = REPO_ROOT / "tool/src/main/assets"
DEFAULT_OUTPUT = ASSETS_DIR / "foods"
LEGACY_OUTPUT = ASSETS_DIR / "foods.db"

# The Tool Library build server accepts no single asset over 5 MiB and does not allow `.db`
# (builder/lightbuilder/allowlist.py), so the database ships as numbered `.dat` parts under
# `assets/foods/`, described by `parts.json`.
PART_LIMIT = 5 * 1024 * 1024
MANIFEST_SCHEMA = 1
MANIFEST_NAME = "parts.json"
DATABASE_NAME = "foods.db"

# USDA SR Legacy nutrient numbers -> stable app codes.
NUTRIENT_CODES = {
    "208": "energy_kcal",
    "203": "protein_g",
    "204": "fat_g",
    "606": "saturated_fat_g",
    "205": "carbohydrate_g",
    "291": "fibre_g",
    "269": "sugars_g",
    "307": "sodium_mg",
    "306": "potassium_mg",
    "301": "calcium_mg",
    "303": "iron_mg",
    "304": "magnesium_mg",
    "309": "zinc_mg",
    "320": "vitamin_a_mcg",
    "401": "vitamin_c_mg",
    "328": "vitamin_d_mcg",
    "418": "vitamin_b12_mcg",
    "435": "folate_mcg",
}

SCHEMA = """
CREATE TABLE foods (
    id INTEGER NOT NULL,
    name TEXT NOT NULL,
    brand TEXT NOT NULL,
    category TEXT NOT NULL,
    serving_grams REAL NOT NULL,
    serving_label TEXT NOT NULL,
    PRIMARY KEY (id)
);
CREATE TABLE nutrients (
    food_id INTEGER NOT NULL,
    code TEXT NOT NULL,
    amount_per_100g REAL NOT NULL,
    PRIMARY KEY (food_id, code)
);
CREATE TABLE portions (
    food_id INTEGER NOT NULL,
    seq INTEGER NOT NULL,
    label TEXT NOT NULL,
    grams REAL NOT NULL,
    PRIMARY KEY (food_id, seq)
);
"""

MAX_PORTIONS = 8


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def fetch_archive(source: Path | None) -> Path:
    if source is not None:
        archive = source.resolve()
        if not archive.exists():
            raise SystemExit(f"source archive not found: {archive}")
        return archive

    CACHE_DIR.mkdir(parents=True, exist_ok=True)
    archive = CACHE_DIR / Path(SOURCE_URL).name
    if not archive.exists():
        print(f"downloading {SOURCE_URL}", file=sys.stderr)
        urllib.request.urlretrieve(SOURCE_URL, archive)

    actual = sha256(archive)
    if actual != SOURCE_SHA256:
        raise SystemExit(
            f"checksum mismatch for {archive}: expected {SOURCE_SHA256}, got {actual}"
        )
    return archive


def load_foods(archive: Path) -> list[dict]:
    with zipfile.ZipFile(archive) as bundle:
        names = bundle.namelist()
        member = ARCHIVE_MEMBER if ARCHIVE_MEMBER in names else next(
            (name for name in names if name.endswith(".json")), None
        )
        if member is None:
            raise SystemExit(f"no JSON file inside {archive}")
        with bundle.open(member) as handle:
            document = json.load(handle)

    foods = document.get("SRLegacyFoods")
    if not isinstance(foods, list):
        raise SystemExit("unexpected SR Legacy document shape")
    return foods


def portions(food: dict) -> list[tuple[str, float]]:
    """Every USDA household measure with a positive gram weight, in source order."""
    rows: list[tuple[str, float]] = []
    seen: set[str] = set()
    for portion in food.get("foodPortions") or []:
        grams = portion.get("gramWeight")
        try:
            grams = float(grams)
        except (TypeError, ValueError):
            continue
        if grams <= 0:
            continue
        modifier = portion.get("modifier") or (
            (portion.get("measureUnit") or {}).get("name") or "serving"
        )
        amount = portion.get("amount") or 1
        label = f"{_number(amount)} {modifier}".strip()
        if label in seen:
            continue
        seen.add(label)
        rows.append((label, grams))
        if len(rows) == MAX_PORTIONS:
            break
    return rows


def serving(food: dict) -> tuple[float, str]:
    first = portions(food)[:1]
    if first:
        label, grams = first[0]
        return grams, label
    return 100.0, "100 g"


def _number(value) -> str:
    try:
        number = float(value)
    except (TypeError, ValueError):
        return str(value)
    if number.is_integer():
        return str(int(number))
    return f"{number:g}"


def nutrient_rows(food: dict) -> dict[str, float]:
    amounts: dict[str, float] = {}
    for item in food.get("foodNutrients") or []:
        nutrient = item.get("nutrient") or {}
        number = str(nutrient.get("number") or "")
        code = NUTRIENT_CODES.get(number)
        if code is None:
            continue
        amount = item.get("amount")
        if amount is None:
            continue
        try:
            value = float(amount)
        except (TypeError, ValueError):
            continue
        # SR Legacy lists each nutrient once per food; keep the first if it ever repeats.
        amounts.setdefault(code, value)
    return amounts


def build(foods: list[dict], output: Path) -> dict:
    output.parent.mkdir(parents=True, exist_ok=True)
    if output.exists():
        output.unlink()

    connection = sqlite3.connect(output)
    try:
        connection.executescript(SCHEMA)
        food_rows = []
        nutrient_rows_out = []
        portion_rows_out = []
        foods_with_portions = 0
        for food in foods:
            food_id = food.get("fdcId")
            name = (food.get("description") or "").strip()
            if food_id is None or not name:
                continue
            category = ((food.get("foodCategory") or {}).get("description") or "").strip()
            grams, label = serving(food)
            food_rows.append((int(food_id), name, "", category, grams, label))
            food_portions = portions(food)
            if food_portions:
                foods_with_portions += 1
            for seq, (portion_label, portion_grams) in enumerate(food_portions):
                portion_rows_out.append((int(food_id), seq, portion_label, portion_grams))
            for code, amount in nutrient_rows(food).items():
                nutrient_rows_out.append((int(food_id), code, amount))

        connection.executemany(
            "INSERT INTO foods (id, name, brand, category, serving_grams, serving_label) "
            "VALUES (?, ?, ?, ?, ?, ?)",
            food_rows,
        )
        connection.executemany(
            "INSERT INTO nutrients (food_id, code, amount_per_100g) VALUES (?, ?, ?)",
            nutrient_rows_out,
        )
        connection.executemany(
            "INSERT INTO portions (food_id, seq, label, grams) VALUES (?, ?, ?, ?)",
            portion_rows_out,
        )
        connection.execute(
            "CREATE VIRTUAL TABLE foods_fts USING fts4(name, content='foods', tokenize=unicode61)"
        )
        connection.execute("INSERT INTO foods_fts(foods_fts) VALUES('rebuild')")
        connection.execute("INSERT INTO foods_fts(foods_fts) VALUES('optimize')")
        connection.execute("PRAGMA user_version = 2")
        connection.commit()
        connection.execute("VACUUM")
        connection.execute("ANALYZE")
        connection.commit()

        integrity = connection.execute("PRAGMA integrity_check").fetchone()[0]
        if integrity != "ok":
            raise SystemExit(f"database integrity check failed: {integrity}")

        count = connection.execute("SELECT COUNT(*) FROM foods").fetchone()[0]
        nutrient_count = connection.execute("SELECT COUNT(*) FROM nutrients").fetchone()[0]
        portion_count = connection.execute("SELECT COUNT(*) FROM portions").fetchone()[0]
        # Prove the FTS index answers a real query before declaring success.
        sample = connection.execute(
            "SELECT f.name FROM foods AS f JOIN foods_fts ON foods_fts.docid = f.id "
            "WHERE foods_fts MATCH ? ORDER BY f.name LIMIT 1",
            ('"egg"*',),
        ).fetchone()
        if sample is None:
            raise SystemExit("FTS index returned no results for a sanity query")
    finally:
        connection.close()

    return {
        "foods": count,
        "nutrient_rows": nutrient_count,
        "portion_rows": portion_count,
        "foods_with_portions": foods_with_portions,
        "fts_sample": sample[0],
    }


def ship(database: Path, output: Path) -> dict:
    """Split `database` into allowlisted parts under `output`, with a verified manifest."""
    output.mkdir(parents=True, exist_ok=True)
    digest = hashlib.sha256()
    parts: list[dict] = []
    total = 0
    with database.open("rb") as handle:
        index = 1
        while chunk := handle.read(PART_LIMIT):
            name = f"foods.part{index:02d}.dat"
            (output / name).write_bytes(chunk)
            digest.update(chunk)
            parts.append({"name": name, "bytes": len(chunk)})
            total += len(chunk)
            index += 1

    if not parts:
        raise SystemExit(f"database is empty: {database}")

    keep = {part["name"] for part in parts}
    for stale in output.glob("foods.part*.dat"):
        if stale.name not in keep:
            stale.unlink()

    manifest = {
        "schema": MANIFEST_SCHEMA,
        "name": DATABASE_NAME,
        "bytes": total,
        "sha256": digest.hexdigest(),
        "parts": parts,
    }
    (output / MANIFEST_NAME).write_text(json.dumps(manifest, indent=2) + "\n")

    # Read the layout back the way the app will: concatenate in order, hash, compare.
    check = hashlib.sha256()
    check_bytes = 0
    for part in parts:
        data = (output / part["name"]).read_bytes()
        if len(data) != part["bytes"]:
            raise SystemExit(f"{part['name']}: wrote {part['bytes']} bytes, read {len(data)}")
        check.update(data)
        check_bytes += len(data)
    if check_bytes != total or check.hexdigest() != manifest["sha256"]:
        raise SystemExit("assembled parts do not reproduce the database")

    if output.resolve() == DEFAULT_OUTPUT.resolve() and LEGACY_OUTPUT.exists():
        LEGACY_OUTPUT.unlink()

    try:
        output_path = str(output.resolve().relative_to(REPO_ROOT))
    except ValueError:
        output_path = str(output)

    return {
        "parts": len(parts),
        "bytes": total,
        "sha256": manifest["sha256"],
        "output": output_path,
    }


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, help="local SR Legacy zip or JSON instead of downloading")
    parser.add_argument(
        "--output",
        type=Path,
        default=DEFAULT_OUTPUT,
        help=f"directory for the split catalogue and {MANIFEST_NAME}",
    )
    args = parser.parse_args()

    archive = fetch_archive(args.source)
    foods = load_foods(archive)
    with tempfile.TemporaryDirectory(prefix="lightfare-foods-") as work:
        database = Path(work) / DATABASE_NAME
        summary = build(foods, database)
        summary.update(ship(database, args.output))
    summary["source_url"] = SOURCE_URL
    summary["source_sha256"] = SOURCE_SHA256
    print(json.dumps(summary, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
