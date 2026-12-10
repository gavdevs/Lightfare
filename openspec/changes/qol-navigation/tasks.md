# Tasks: navigation, quick add, meal skipping

## 1. Footer chrome

- [ ] 1.1 One `Footer` composable: left glyph slot, centre circle-plus, right glyph slot.
- [ ] 1.2 Icon-only chrome: fast/list/back/settings glyphs, no words anywhere in header or
      footer; header settings becomes the gear; footer ≤ 4 grid units, header ≤ 3.
- [ ] 1.3 Every icon carries a content description (`Back`, `Home`, `Add food`, `Diary`,
      `Fasting`, `Settings`) for tests and accessibility.
- [ ] 1.4 Every panel renders the footer in a fixed (non-scrolling) position; left slot
      `BACK`, or `HOME` on home. No panel adds a second back control elsewhere.
- [ ] 1.5 Remove any exit path that assumed a system back gesture; move `CLEAR DATA`,
      `EXPORT JSON`, `COPY`, `SAVE` out of the footer into panel rows.

## 2. Quick add

- [ ] 2.1 Meal picker screen (BREAKFAST/LUNCH/DINNER/SNACKS) with clock-based preselection.
- [ ] 2.2 Centre slot opens the picker, then the existing add flow with the meal fixed.
- [ ] 2.3 Return to the originating panel after save or cancel.

## 3. Skipping

- [ ] 3.1 Additive table `meal_skips(date, meal, created_at)` + migration.
- [ ] 3.2 Diary `SKIP` / `UNSKIP`, `SKIPPED` state, entries preserved, totals unchanged.
- [ ] 3.3 Backup carries skips; older backups import with none.

## 4. Verification

- [ ] 4.1 Unit tests: meal-by-clock, footer slot per panel, skip round trip.
- [ ] 4.2 Gates: `:tool:testDebugUnitTest`, `:tool:assembleDebug`,
      `:tool:lightSdkValidateDependencies`, `openspec validate --strict`.
- [ ] 4.3 Device: from diary reach home via the footer; quick-add a food into snacks;
      skip breakfast and unskip it.
