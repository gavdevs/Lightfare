# Tasks: food details with amount editing

## 1. Entry access

- [ ] 1.1 Remove the today-only gate on opening an entry from a meal; keep `add` today-only.
- [ ] 1.2 Entry rows are selectable on every diary date.

## 2. Detail content

- [ ] 2.1 Identity block: name, meal · date · amount.
- [ ] 2.2 Entry totals block: calories and macros, driven by the pending amount.
- [ ] 2.3 Full nutrient table: macros first, then twelve micronutrients, units, %DV,
      `unknown` preserved.
- [ ] 2.4 Serving equivalents and source line (bundled / custom / label).

## 3. Amount editing

- [ ] 3.1 Step the current unit with `−`/`+`; `UNIT` cycles g → oz → serving.
- [ ] 3.2 Live recalculation of every displayed amount before save.
- [ ] 3.3 `SAVE` commits; leaving discards the pending change.
- [ ] 3.4 Delete keeps its confirmation and updates totals.

## 4. Verification

- [ ] 4.1 Unit tests: unit round trip, doubling grams doubles amounts, unknown never zero.
- [ ] 4.2 Gates: `:tool:testDebugUnitTest`, `:tool:assembleDebug`,
      `:tool:lightSdkValidateDependencies`, `openspec validate --strict`.
- [ ] 4.3 Device: open a peanut-butter entry, read the full table, change 16 g → 32 g and see
      calories double before saving; open a previous day's entry.
