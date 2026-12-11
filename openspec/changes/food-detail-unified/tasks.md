# Tasks — food-detail-unified

Five cards. The owner is testing on the phone between cards, so each one leaves the app installable.

## Card G1 — the picker, restyled

- [ ] G1.1 `ui/PickerScreen.kt`: delete the hairline between rows and the leading dot.
- [ ] G1.2 Rows at least three grid units tall; label at the type size quick add uses for its rows,
      centred; label brighter when selected, the rest one step dimmer.
- [ ] G1.3 Selected row marked by an unfilled circle at the trailing edge — an SDK icon if the set has
      one, otherwise a drawn ring of the same stroke as the app's other glyphs. It sits in the row, so
      long labels never collide with it.
- [ ] G1.4 The list starts at least one grid unit below the top bar.
- [ ] G1.5 The same component serves every caller unchanged: settings rows, fasting window, and the
      food's unit list. No caller may pass lines or marks of its own.
- [ ] G1.6 Record on the emulator: a two-option set and a five-option set, with measured row height.

## Card G2 — the amount band and equal marks

- [ ] G2.1 Replace `StepGlyph` with drawn geometry: minus is one horizontal bar, plus is two bars, at
      the same length and stroke width, in the app's glyph colour. Verify by measurement, not by eye:
      both marks' bounding boxes are equal to within a pixel.
- [ ] G2.2 Each mark keeps at least a two-grid-unit touch target; the marks sit at the panel's gutters.
- [ ] G2.3 The band between them becomes one clickable region spanning the full content width; tapping
      anywhere in it — including above and below the number — opens the number editor. The number stays
      centred with at least one grid unit of clearance from each mark.
- [ ] G2.4 Confirm no other stepper exists: `grep -rn "changeQuantity\|StepGlyph" tool/src/main/kotlin`
      names only the one food screen.
- [ ] G2.5 Tests: the band's hit region covers the whole width (pure layout model or a fraction helper
      in `domain/`), and the two marks' dimensions are equal by construction — one constant pair.

## Card G3 — one food screen

- [ ] G3.1 Extract the entry detail panel into one composable used by both flows, with the food, the
      amount state, the unit list and two callbacks only: `onAdd` and `onSave`/`onDelete`.
- [ ] G3.2 The add flow navigates to that screen with the target meal, and its footer carries the add
      action; the diary's entry route opens the same screen with trash and save. Kickers differ; nothing
      else may.
- [ ] G3.3 Delete the duplicate panel from `ui/AddScreen.kt`; the file keeps search, barcode, meal
      choice and custom foods, and no food rendering of its own.
- [ ] G3.4 One view model for the screen's amount/unit state, so both flows share the parse, the steps
      and the notices. `ui/AmountEdit.kt` stays the only amount editor.
- [ ] G3.5 Tests: a pure `FoodScreenUse` (add vs edit) that decides the kicker and the footer, and that
      refuses any third combination; both flows produce the same unit list for the same food.
- [ ] G3.6 Emulator: add a food from search, then open the same entry from the diary, and screenshot
      both — they must be the same layout, differing only in footer and kicker.

## Card G4 — search gives its width to results

- [ ] G4.1 Remove the barcode control from the search field's row (`ui/AddScreen.kt`, the
      `LightBarButton.Text("BARCODE")` at the field) and put the list directly under the field.
- [ ] G4.2 With the query empty, draw a barcode row below the field that opens the scanner; with a
      query present, draw no barcode control at all.
- [ ] G4.3 Tests: barcode row present only for an empty query; result list's first row sits directly
      under the field.

## Card G5 — home's bar

- [ ] G5.1 The gap between the last macro row and the stacked bar becomes at least 1.5 grid units;
      rows above and content below keep their positions.
- [ ] G5.2 Record the before/after gap on the emulator in the verdict.

## Gates

```bash
export PATH="/usr/sbin:/usr/bin:$PATH"
export ANDROID_HOME=$HOME/.local/share/light-tern-toolchain/android-sdk
export JAVA_HOME=$HOME/.local/opt/temurin21
bash scripts/check-sdk-pristine.sh
./gradlew :tool:testDebugUnitTest :tool:lightSdkValidateDependencies
./gradlew :tool:assembleRelease --no-build-cache -DlightSdk.unsigned=true \
  -DlightSdk.toolOnly=true -DlightSdk.abiFilters=arm64-v8a
npx -y @fission-ai/openspec@latest validate food-detail-unified --strict
```

225 tests pass today; new tests are additions.

## Owner review, not implementation

The phone walkthrough, the `versionCode` bump (0.3.1 / 6 when he says), docs, tag, submission. The
screenshots in `docs/screenshots/` still show 0.2.0 and are recaptured at the release gate.

## Card T — one type map for the whole app

- [ ] T1 `ui/Typography.kt`: the six roles and their variants, one enum, one composable
      (`RoleText(text, role, …)`) so a call site names a role and never a variant. A JVM test asserts
      the map is exactly those six pairs and that no role maps to `Title`, `Paragraph`,
      `ParagraphWide`, `Subheading` or `Micro`.
- [ ] T2 Re-point every call site to a role, using the table in `specs/typography/spec.md`. Most of the
      92 `Detail` sites become `BODY`; section labels stay `KICKER`.
- [ ] T3 The specific corrections: settings label and value both `BODY`; the nutrient table's name,
      amount and percentage all `BODY` with tabular figures; the amount control `ITEM`; home's kcal-left
      and the water/weight figures both `HERO`; the clock-suggested meal row no longer shrinks.
- [ ] T4 Guard: `grep -rn "LightTextVariant" tool/src/main/kotlin | grep -v "ui/Typography.kt"` returns
      nothing.
- [ ] T5 Emulator: screenshot home, the diary, a food screen, settings and the picker; report the
      measured size of each role and whether any row now clips or wraps.
