# Tasks

## 1. Retire the fit-one-screen rule

- [ ] 1.1 Delete every shrink-to-fit device on the home panel: no reduced variant chosen by text length, no negative spacing, no "keeps all three pairs on the line" comment path.
- [ ] 1.2 Verify the panel scrolls with `LightScrollBarPosition.None` and that long content simply runs past the fold.
- [ ] 1.3 Record in `AGENTS.md` that home density is not a goal and the day is not required to fit one screen.

## 2. Type scale

- [ ] 2.1 Home numbers use `LightTextVariant.Heading`; row labels and values use `Detail`; helper lines `Detail` + `lighten`.
- [ ] 2.2 Remove every `Superfine` use from `HomeScreen.kt` (keep it for wheel rows elsewhere).
- [ ] 2.3 Unit test or screenshot harness check: no home text variant smaller than `Detail`.

## 3. Spacing rhythm

- [ ] 3.1 One grid unit between rows inside a section; two grid units above a section header and either side of a `SectionDivider`.
- [ ] 3.2 Rail and segmented bar stay one grid unit tall with two units of clearance above and below.
- [ ] 3.3 Reduce the home title block's top inset so the first section header is not pushed down.

## 4. Vertical macros

- [ ] 4.1 Replace `MacroLegend`'s horizontal row with three stacked `MacroRow`s: shade marker, label, `amount / target`, percentage of energy.
- [ ] 4.2 Order protein, carbohydrate, fat; marker shade matches the segmented bar segment order.
- [ ] 4.3 Keep `MacroEnergyBar` below the rows with its percentage labels.
- [ ] 4.4 Keep the net-carb line two grid units below the bar.
- [ ] 4.5 Unknown macro row reads unknown at full size.

## 5. Water

- [ ] 5.1 Header row: label left, `total / goal` right, both `Detail`.
- [ ] 5.2 Glyph row taller (1.5 grid units) with no `+1` label competing with the glyphs.
- [ ] 5.3 Line naming container size and container count, e.g. `8 GLASSES · 250 ML EACH · 84.5 FL OZ GOAL`.
- [ ] 5.4 Hold hint kept, as a `Detail` line under the glyphs.
- [ ] 5.5 Glyph tap sets the total to that container count; glyph `content-desc` names the container number and the volume reached.
- [ ] 5.6 Default container is 8 fl oz (236.6 ml) for a fresh install; a custom container is described in the unit system in force with its ml value.

## 6. Fasting card

- [ ] 6.1 Restore the card: remaining/elapsed time at `Heading`, window line, alarm control, start/end row.
- [ ] 6.2 Alarm control visible in the card and toggles the window alert directly.
- [ ] 6.3 Window is editable from the card (wheel editor in place), not only from Settings.
- [ ] 6.4 Idle and active states both keep the alarm and window visible.

## 7. Footer

- [ ] 7.1 Remove the hand-drawn house from `Footer.kt`/`Glyphs.kt`; home slot is empty at root.
- [ ] 7.2 Left slot is `LightIcons.BACK` when history is non-empty; centre and right slots stay SDK glyphs.
- [ ] 7.3 Shrink glyph boxes to reduce bar height; keep the one-grid-unit stroke weight.
- [ ] 7.4 No `onBackPressed` override; back still pops panel history and exits at root.

## 8. Gates

- [ ] 8.1 `./gradlew :tool:testDebugUnitTest`
- [ ] 8.2 `./gradlew :tool:assembleDebug`
- [ ] 8.3 `./gradlew :tool:lightSdkValidateDependencies`
- [ ] 8.4 `npx -y @fission-ai/openspec@latest validate home-legibility --strict`
