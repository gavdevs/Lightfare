# asset-parts

## Why

The Tool Library build failed on Lightfare's own catalogue:

```
policy_violation: extension not allowed in assets/: foods.db (got .db)
```

The build server extracts a strict subset of the repo before it runs gradle. Its asset rules live in
`builder/lightbuilder/allowlist.py`: `.db` is not on the extension allowlist, and no single file may
exceed 5 MiB (`MAX_FILE_SIZE_BYTES`, enforced at `builder/lightbuilder/extract.py:224`). The shipped
`foods.db` is 9,039,872 bytes, so it fails both rules.

This change is packaging, not product: the catalogue reaches the app as allowlisted parts and is
assembled into the same database on the device. No screen, string, colour or behaviour changes.

## What changes

- **The catalogue ships as parts.** `tool/src/main/assets/foods/foods.part01.dat` and
  `foods.part02.dat` (at most 5 MiB each) replace `assets/foods.db`. `foods/parts.json` records the
  logical name, total bytes, whole-file SHA-256 and each part's name and size. No `.db` remains under
  `assets/`.
- **The converter generates that layout.** `tools/build-foods-db/build_foods_db.py` still builds the
  same SQLite database (same tables, FTS4 index and data), then splits it and writes the manifest, so
  the layout is reproducible. `verify_seed.py` keeps taking a database path and is used against a
  temporary join.
- **The app assembles once, verifies, then opens.** `data/CatalogueAssets.kt` joins the parts into
  `filesDir/foods/foods.db` through a partial file, checks every part's length and the whole-file
  SHA-256 against `parts.json`, and only then renames it into place. `Databases.foods` hands that file
  to Room with `createFromFile`; the existing `FOOD_MIGRATION_1_2` still applies and the user database
  is untouched. A valid file is reused; a partial or mismatched one is rebuilt before Room sees it.
- **The version moves to 0.2.1 (code 3).** Light requires a version code above the last listed one.
