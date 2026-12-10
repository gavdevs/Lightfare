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
