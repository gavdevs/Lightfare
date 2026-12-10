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
