# Tasks — ui-round-4

## Card D — restore the approved home, fasting off it

- [x] D1 `MacroEnergyBar`: bar holds no text; three percentage labels drawn below, centred under their own segments at `Detail`, lightened; absent macro prints nothing; `SHARE OF MACRO ENERGY` caption deleted.
- [x] D2 Remove the fasting section and the fasting button from home; `HomeSection` loses `FASTING`; ordering is remaining, macros, water, micronutrients, week; no fasting word remains in `HomeScreen.kt`.
- [x] D3 Rhythm restored: kickers `Detail`, macro values `Paragraph`, 0.6 units between rows, 0.4 from header to first row, 2 units at section boundaries, rail keeps 2 units of air.
- [x] D4 Footer glyph boxes smaller, stroke unchanged, bar height stable across left-glyph changes; measured height reported.
- [x] D5 Quick add diffed against `c95d3f8`; any drift from the approved layout restored. No new features.
- [x] D6 Tests updated for the new `HomeSection` order and the percentage labelling function.

## Gates

- [x] `./gradlew :tool:testDebugUnitTest`
- [x] `./gradlew :tool:assembleDebug`
- [x] `./gradlew :tool:lightSdkValidateDependencies`
- [x] `npx -y @fission-ai/openspec@latest validate ui-round-4 --strict`

## Card G — bring the icons back

- [x] G1 All five section headers carry a one-unit local glyph on the leading edge: flame (remaining), leaf (macros), drop (water), star (micronutrients), seven-day chart (week).
- [x] G2 Diary and quick-add meal rows carry the breakfast/lunch/dinner/snacks glyph beside the name, inside the row's existing height.
- [x] G3 One local family: shared 1 dp stroke, square caps, mitred joins, no fills; SDK `LightIcons` stays on bar controls.
- [x] G4 Decorative glyphs cleared from semantics; a glyph that labels a control keeps a content description.
- [x] G5 Micronutrient rows: one unit between rows, 0.6 above the first, every ranked row drawn and the list scrolls.
- [x] G6 Meal glyph mapping covered by JVM test; one meal row measured before and after.

## Card E — the fasting page

- [x] E1 Entry: the footer's left slot at root carries the alarm glyph and opens `FastScreen`; back returns home; home's content is otherwise untouched.
- [x] E2 Type: no text below `Detail`; timer `Heading`, window word and alarm row `Detail`; rows 0.6 units, header to first row 0.4, section boundaries 2.
- [x] E3 Controls: full-width start/end row; tappable window row expanding the window editor in place; alarm row toggles the window alert; all three above the fold.
- [x] E4 Data: streak, average over the last seven completed fasts, longest in that window; `Detail` label with `Paragraph` value; unknown never zero.
- [x] E5 Chart: seven columns, one bar per day, 1 dp dashed target hairline, met bars content white, short bars secondary, absent columns empty, day initials only.
- [x] E6 Data source: `FastDao.recentlyCompleted(limit)` reads the existing `fasts` table; `FastHistory.bucket` is pure and unit-tested.
- [x] E7 Screenshots: idle, active, three days of history.
- [x] E8 Gates green; `openspec validate ui-round-4 --strict` passes.

## Card F — quick add: marks and a weigh-in

- [x] F1 Meal rows carry the breakfast/lunch/dinner/snacks marks; every quick-add label shares one left edge; the glyph box is the footer's 1.5 units at the shared 1 dp stroke.
- [x] F2 The search field gains the search mark at its leading edge; field position and full-width rule unchanged.
- [x] F3 A `WEIGHT` row follows the four meals; it reads today's value in the unit in force, or `LOG TODAY` when the day has none.
- [x] F4 Weight entry opens for today; the wheel steps 0.1 of the unit in force; typed entry refuses non-numbers, signs and out-of-range values, naming the reason.
- [x] F5 Saving upserts `weights(date, kg, created_at)` (one row per day) and updates the stored body weight; no diary entry, calorie or macro write.
- [x] F6 Returning to quick add re-reads today's value; home and settings read the new weight on their next load; home is not relaid out.
- [x] F7 Tests: same-day replace leaves one row, out-of-range input is refused, quick-add row order holds with weight present.
- [x] F8 Screenshots: quick add with marks, weight entry open, quick add showing today's value; device shows the day's calorie total unchanged.
- [x] F9 Gates green; `openspec validate ui-round-4 --strict` passes.

## Card K — fasting empty state and the clipped history block

- [x] K1 When the last seven days hold no completed fast, the chart draws no bars and no target hairline; one lightened `Detail` line, `NO COMPLETED FASTS YET`, sits inside the chart area. No zero bar, no bare dashed baseline.
- [x] K2 With at least one completed fast the chart is unchanged: dashed 1 dp target line, met bars content white, short bars secondary, absent days empty.
- [x] K3 The chart container is three grid units so the `HISTORY` heading clears the footer fold at rest (measured 1067–1116, full 49 px) instead of being cut at the fold.
- [x] K4 The page keeps its scroll with no bar; the streak/average/longest rows stay at full height and are reachable by scrolling.
- [x] K5 Screenshots: fasting page with no completed fasts (empty-state line, whole `HISTORY`) and with one seeded fast (bar plus target line); the seeded row is removed afterwards.
