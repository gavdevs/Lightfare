# Tasks: navigation, quick add, meal skipping

## 1. Footer chrome

- [x] 1.1 One `Footer` composable: left glyph slot, centre circle-plus, right glyph slot.
- [x] 1.2 Icon-only chrome: fast/list/back/settings glyphs, no words in the footer; header
      settings becomes the gear; footer ≤ 4 grid units, header ≤ 3.
- [x] 1.3 Every icon carries a content description (`Back`, `Home`, `Add food`, `Diary`,
      `Fasting`, `Settings`) for tests and accessibility.
- [x] 1.4 Every panel renders the footer in a fixed (non-scrolling) position; left slot
      `BACK`, or `HOME` on home. No panel adds a second back control elsewhere.
- [ ] 1.5 Remove any exit path that assumed a system back gesture; move `CLEAR DATA`,
      `EXPORT JSON`, `COPY`, `SAVE` out of the footer into panel rows.

## 2. Quick add

- [x] 2.1 Meal picker screen (BREAKFAST/LUNCH/DINNER/SNACKS) with clock-based preselection.
- [x] 2.2 Centre slot opens the picker, then the existing add flow with the meal fixed.
- [x] 2.3 Return to the originating panel after save or cancel.

## 3. Skipping

- [x] 3.1 Additive table `meal_skips(date, meal, created_at)` + migration.
- [x] 3.2 Diary `SKIP` / `UNSKIP`, `SKIPPED` state, entries preserved, totals unchanged.
- [x] 3.3 Backup carries skips; older backups import with none.

## 4. Verification

- [x] 4.1 Unit tests: meal-by-clock, footer slot per panel, skip round trip.
- [x] 4.2 Gates: `:tool:testDebugUnitTest`, `:tool:assembleDebug`,
      `:tool:lightSdkValidateDependencies`, `openspec validate --strict`.
- [ ] 4.3 Device: from diary reach home via the footer; quick-add a food into snacks;
      skip breakfast and unskip it.

## 5. Panel inputs

- [x] 5.1 The add panel's search field spans the panel content width: its rule shares the
      body's left and right edges, with no inset box.
