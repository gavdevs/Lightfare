# Seed database builder

`build_foods_db.py` downloads USDA FoodData Central **SR Legacy**, maps the 18 nutrient numbers
Lightfare understands, and writes the read-only database shipped in `tool/src/main/assets/foods.db`.
Python 3 standard library only; nothing here is shipped in the APK.

## Resolved source

- Dataset: FoodData Central SR Legacy (public domain, CC0)
- Download URL: <https://fdc.nal.usda.gov/fdc-datasets/FoodData_Central_sr_legacy_food_json_2018-04.zip>
- Archive SHA-256: `0fe8ae486a2c8eb42cb96413f058deb51863a46c8fb8eeb4b1fb45006dd338ef`
- Archive size: 13,456,312 bytes
- JSON member: `FoodData_Central_sr_legacy_food_json_2018-04.json`

## Measured output

- Output: `tool/src/main/assets/foods.db`
- Foods: **7,793**
- Nutrient rows: **130,363**
- File size: **8,359,936 bytes** (7.97 MiB)
- SHA-256: `ec59d38daae99c1473589e6488b9293983ed87d843f7a18696516feb27f23e9f`
- FTS4 sanity query (`"egg"*`) returns results.

## Schema

```sql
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
CREATE VIRTUAL TABLE foods_fts USING fts4(name, content='foods', tokenize=unicode61);
```

`serving_grams`/`serving_label` come from the first USDA food portion with a positive gram weight;
when a food has none the serving is `100 g`. Values with no USDA amount are omitted, so the app reads
them as unknown, never zero. `brand` is empty because SR Legacy is generic food data.

## Nutrient codes

| USDA number | App code | Unit |
|---|---|---|
| 208 | `energy_kcal` | kcal |
| 203 | `protein_g` | g |
| 204 | `fat_g` | g |
| 606 | `saturated_fat_g` | g |
| 205 | `carbohydrate_g` | g |
| 291 | `fibre_g` | g |
| 269 | `sugars_g` | g |
| 307 | `sodium_mg` | mg |
| 306 | `potassium_mg` | mg |
| 301 | `calcium_mg` | mg |
| 303 | `iron_mg` | mg |
| 304 | `magnesium_mg` | mg |
| 309 | `zinc_mg` | mg |
| 320 | `vitamin_a_mcg` | µg RAE |
| 401 | `vitamin_c_mg` | mg |
| 328 | `vitamin_d_mcg` | µg |
| 418 | `vitamin_b12_mcg` | µg |
| 435 | `folate_mcg` | µg DFE |

Net carbohydrate is derived in the app as carbohydrate minus fibre, floored at zero.

## Rebuild

```bash
python3 tools/build-foods-db/build_foods_db.py
# or, from a downloaded archive:
python3 tools/build-foods-db/build_foods_db.py --source /path/to/FoodData_Central_sr_legacy_food_json_2018-04.zip
```

The script caches the archive under `tools/build-foods-db/.cache/`, verifies the pinned SHA-256,
writes `tool/src/main/assets/foods.db`, and prints the measured counts and file size.

`verify_seed.py` reads the shipped database back with Python's `sqlite3`; the JVM
`SeedDatabaseTest` runs it to check that a known food returns the USDA kcal and macros per 100 g.
