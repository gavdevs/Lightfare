#!/usr/bin/env python3
"""Read a known food back out of the shipped foods.db, for the JVM seed test.

Prints simple key=value lines so the test does not need a JSON parser:
    id=...
    serving_grams=...
    serving_label=...
    portions=<count>
    portion.<seq>=<label>|<grams>
    fts_hits=...
    <nutrient_code>=<amount_per_100g>
"""

from __future__ import annotations

import sqlite3
import sys


def main() -> int:
    if len(sys.argv) != 3:
        print("usage: verify_seed.py <foods.db> <exact food name>", file=sys.stderr)
        return 2

    database, name = sys.argv[1], sys.argv[2]
    connection = sqlite3.connect(f"file:{database}?mode=ro", uri=True)
    try:
        row = connection.execute(
            "SELECT id, serving_grams, serving_label FROM foods WHERE name = ?",
            (name,),
        ).fetchone()
        if row is None:
            print(f"food not found: {name}", file=sys.stderr)
            return 1

        food_id, serving_grams, serving_label = row
        print(f"id={food_id}")
        print(f"serving_grams={serving_grams}")
        print(f"serving_label={serving_label}")

        portions = list(
            connection.execute(
                "SELECT seq, label, grams FROM portions WHERE food_id = ? ORDER BY seq",
                (food_id,),
            )
        )
        print(f"portions={len(portions)}")
        for seq, label, grams in portions:
            print(f"portion.{seq}={label}|{grams}")

        for code, amount in connection.execute(
            "SELECT code, amount_per_100g FROM nutrients WHERE food_id = ? ORDER BY code",
            (food_id,),
        ):
            print(f"{code}={amount}")

        words = [word for word in name.lower().replace(",", " ").split() if word]
        match = " ".join(f'"{word}"*' for word in words)
        hits = [
            hit[0]
            for hit in connection.execute(
                "SELECT f.name FROM foods AS f JOIN foods_fts ON foods_fts.docid = f.id "
                "WHERE foods_fts MATCH ? ORDER BY f.name LIMIT 20",
                (match,),
            )
        ]
        print(f"fts_hits={'|'.join(hits)}")
    finally:
        connection.close()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
