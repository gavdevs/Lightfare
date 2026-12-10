# Tasks: food details with amount editing

## 1. Entry access

- [x] 1.1 Remove the today-only gate on opening an entry from a meal; keep `add` today-only.
- [x] 1.2 Entry rows are selectable on every diary date.

## 2. Detail content

- [x] 2.1 Identity block: name, meal · date · amount.
- [x] 2.2 Entry totals block: calories and macros, driven by the pending amount.
- [x] 2.3 Full nutrient table: macros first, then twelve micronutrients, units, %DV,
      `unknown` preserved.
- [x] 2.4 Serving equivalents and source line (bundled / custom / label).

## 3. Amount editing

- [x] 3.1 Step the current unit with `−`/`+`; `UNIT` opens a dropdown of grams, ounces,
      serving and the food's USDA portions.
- [x] 3.2 Live recalculation of every displayed amount before save.
- [x] 3.3 `SAVE` commits; leaving discards the pending change.
- [x] 3.4 Delete keeps its confirmation and updates totals.
- [x] 3.5 Choosing a USDA portion starts at one measure and multiplies its gram weight by the
      count; saving still stores only grams.

## 4. Verification

- [x] 4.1 Unit tests: unit round trip, doubling grams doubles amounts, unknown never zero,
      portion resolution and the no-portion fallback.
- [x] 4.2 Gates: `:tool:testDebugUnitTest`, `:tool:assembleDebug`,
      `:tool:lightSdkValidateDependencies`, `openspec validate --strict`.
- [x] 4.3 Device: open a peanut-butter entry, read the full table, change 16 g → 32 g and see
      calories double before saving; open a previous day's entry.
- [x] 4.4 Converter: rebuild the seed and read back a multi-portion food (egg, six portions).
