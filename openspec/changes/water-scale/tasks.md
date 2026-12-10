# Tasks: water scale

## 1. Storage

- [x] 1.1 `water(date PRIMARY KEY, millilitres, updated_at)`; migration sums legacy rows per date.
- [x] 1.2 `setTotal(date, ml)` idempotent; no append-only increments left in the UI path.
- [x] 1.3 Backup exports/imports the daily total; legacy backups sum on import.

## 2. Container setting

- [x] 2.1 `settings.water_container_ml` default 250, with `GLASS 8 FL OZ` / `BOTTLE 16 FL OZ` /
      `CUSTOM` options.
- [x] 2.2 Glyph count derives from goal ÷ container, clamped to 12 with `+n` overflow.

## 3. The section

- [x] 3.1 Glyph row: filled / partial / outline at 1 dp stroke; cursor marks the current glyph.
- [x] 3.2 Wheel stepping updates total and fill together.
- [x] 3.3 Selecting a glyph sets the total to that index.
- [x] 3.4 `HOLD` opens custom amount entry (container choice + numeric).

## 4. Verification

- [x] 4.1 Unit tests: stepping, jump, partial fill, overflow, migration sums, idempotent writes.
- [x] 4.2 Gates: `:tool:testDebugUnitTest`, `:tool:assembleDebug`,
      `:tool:lightSdkValidateDependencies`, `openspec validate --strict`.
- [ ] 4.3 Device: turn the wheel up six glasses, jump back to three, log a 16 fl oz bottle,
      restart and confirm the total is unchanged.
