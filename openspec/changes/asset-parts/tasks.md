# Tasks — asset-parts

## Card A — the shipped layout

- [x] A1 `tools/build-foods-db/build_foods_db.py` writes `tool/src/main/assets/foods/` instead of
      `assets/foods.db`: numbered `.dat` parts of at most 5 MiB and a `parts.json` manifest carrying
      the logical name, total bytes, whole-file SHA-256 and each part's name and size.
- [x] A2 The script removes a legacy `assets/foods.db` and stale parts, and verifies the written
      layout by joining the parts and comparing the hash before printing its summary.
- [x] A3 Regenerate the committed asset: two parts (5,242,880 + 3,796,992 bytes) reproducing the
      9,039,872-byte database with SHA-256
      `e95d959f389dbacaea5d79a932e186c1f19c47160fbd7c3f6878cd50cfd444c1`.

## Card B — the app opens the catalogue

- [x] B1 `data/CatalogueAssets.kt` reads `foods/parts.json`, joins the parts into
      `filesDir/foods/foods.db` via a `.partial` file, and checks part lengths, total bytes and the
      whole-file SHA-256 before renaming it into place.
- [x] B2 `Databases.foods` assembles (or reuses) the verified file and calls `createFromFile`, keeping
      `FOOD_MIGRATION_1_2` and the unchanged `lightfare.db`.
- [x] B3 A valid file is reused on the next launch; a short, partial or hash-mismatched file is rebuilt
      rather than opened, and no partial file survives a failure.

## Card C — tests and docs

- [x] C1 `SeedDatabaseTest` joins the parts into a temporary database for `verify_seed.py`.
- [x] C2 `AssetPartsTest` asserts every asset is ≤ 5 MiB, no `.db` ships, and the parts' join matches
      `parts.json` in both `bytes` and `sha256`.
- [x] C3 `CatalogueAssetsTest` covers assembly once, reuse, rebuild on mismatch and rejection of a bad
      part without publishing a file.
- [x] C4 `docs/tool-library.md` names `foods/parts.json` in the catalogue claim.
- [x] C5 Bump `tool/lighttool.toml` to `versionName = "0.2.1"`, `versionCode = 3`.

## Card D — gates

- [x] D1 `python3 tools/build-foods-db/build_foods_db.py` regenerates the committed layout.
- [x] D2 `./gradlew :tool:testDebugUnitTest :tool:assembleDebug :tool:lightSdkValidateDependencies`
- [x] D3 `npx -y @fission-ai/openspec@latest validate asset-parts --strict`
