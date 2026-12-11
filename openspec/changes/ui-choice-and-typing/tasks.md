# Tasks — ui-choice-and-typing

Seven cards, in this order. P1 unblocks the rest; P2–P4 are the owner's three sharpest complaints.

## Card P1 — one picker, used everywhere

- [x] P1.1 Add `ui/PickerScreen.kt`: a `LightScreen` panel taking a title, the options as display
      strings, the selected index and a `(Int) -> Unit` callback. Top bar = title + the standard
      `PanelTopBar` back control. Body = `FareScroll` of rows, each full content width, centred text,
      at least two grid units tall, hairline between rows, current value marked (brighter, plus a
      leading mark) or unmarked. Tap = call back, then `goBack()`; back = `goBack()` with no call.
- [x] P1.2 Row content describes itself: `<option>, selected` / `<option>`.
- [x] P1.3 Add `domain/Choices.kt`: pure builders returning the option labels and the selected index
      for each set the app picks from (unit system, default serving unit, sex, activity, diet preset,
      goal rate, water container, fasting window presets). One function per set, no Android imports.
- [x] P1.4 JVM tests for `Choices`: every enum value appears once, in a stable order, and the selected
      index round-trips (`indexOf(value) == selectedIndex`).
- [ ] P1.5 Prove the return path on the emulator: pick, land back on the caller with its view model
      intact and its value updated, back out of a picker and change nothing.

## Card P2 — the amount is typed

- [x] P2.1 `domain/Portions.kt`: steps become `GRAM 5.0`, `OUNCE 0.5`, `SERVING 0.5`, `PORTION 1.0`;
      keep the four-decimal rounding rule. Update `domain/ServingEdit.kt` if it hard-codes 0.25.
- [ ] P2.2 Add flow (`ui/AddScreen.kt`): the amount text is tappable and opens `editText` prefilled
      with `Format.quantity(quantity)`, `submitLabel = "SET"`; submit parses, refuses non-positive and
      non-numeric with `viewModel.reportError(...)`, otherwise sets the amount in the current unit.
- [ ] P2.3 Logged item (`ui/EntryEditScreen.kt`): same typing path on its amount, sharing one helper
      with the add flow so the parse and the notices cannot drift.
- [x] P2.4 `−`/`+` in both places: hit area at least two grid units per side (padding, not a bigger
      row), glyph size up one step. No other geometry in the row moves.
- [x] P2.5 Tests: each unit's step, ten gram presses from 100 reach 50, `0`/negative/text refused, and
      a typed value lands in grams on save.

## Card P3 — every serving is offered

- [ ] P3.1 Add flow's unit control opens the P1 picker instead of `cycleUnit()`; options are
      `EntryDetail.unitChoices(servingGrams, portions)` rendered as `GRAMS`, `OUNCES`, `SERVING`,
      then `1 PORK CHOP - 85 G` per portion (upper case, explicit `Locale.US`).
- [ ] P3.2 Logged item's unit menu becomes the same picker; delete the inline expanding list and
      `unitMenuOpen` from `EntryEditState`.
- [x] P3.3 Portions come from `FoodRepository.portions(foodId)` for catalogue foods and from
      `remoteFood.servings` for Fat Secret foods, as today. A food with no portions shows three rows.
- [x] P3.4 Choosing a portion = one measure and its gram weight; grams/ounces/serving keep canonical
      grams (today's `chooseUnit` rules, unchanged).
- [x] P3.5 Tests: portion list order and labels; choosing the second portion; a portion-less food.

## Card P4 — the diary's plus goes straight to search

- [x] P4.1 `ui/DiaryScreen.kt`: delete the inline chooser (`MealChoice`, `chooserMeal`,
      `closeChooser`, `onChooserAdd/Copy/Cancel`). A row's plus calls `rowHit(MealRowHit.Action(meal))`
      and that action navigates straight to `AddScreen(today, meal, history)`.
- [x] P4.2 The chevron moves to the leading edge of the meal row, before the meal name; the plus stays
      trailing. Their hit areas are separated by at least one grid unit; the toggle target is the
      chevron and the meal name, the action target is the plus only.
- [x] P4.3 `ui/AddScreen.kt`: a `COPY FROM YESTERDAY` row appears when yesterday's same meal has at
      least one entry (`DiaryAccordion.copyOffered`), and opens the existing `CopyScreen` for that day
      and meal. Nothing renders when it is empty.
- [x] P4.4 Tests: `DiaryAccordion.hit` still returns an action for `Action`; a plus tap produces no
      toggle; copy offered only when the previous day has entries; no chooser state remains.

## Card P5 — fasting page stops squashing

- [x] P5.1 `ui/FastScreen.kt`: lay the page out inside `FareScroll` at the panel's normal type sizes
      and spacing; remove whatever compresses type, glyphs, heights or spacing to fit one screen.
- [x] P5.2 The window choice (`PRESET_HOURS` row at `FastScreen.kt:436`) becomes the P1 picker,
      labelled by `Fasting.windowLabel(preset)`, current one marked.
- [x] P5.3 The active-fast view, history and start/stop behaviour are unchanged.
- [ ] P5.4 Tests: presets list and selection mapping; the page's content is not clipped (structure
      test on the composable tree is not available — assert the pure layout model if P5.1 introduces
      one, otherwise record the emulator check in the verdict).

## Card P6 — fasting as a feature switch

- [x] P6.1 `SettingsEntity`: add `fastingFeatureOn: Boolean = true`, with the Room migration or
      defaulted column that keeps existing installs reading `true`. Keep `fastingEnabled` as the alarm
      switch and say so in its name or its doc comment.
- [x] P6.2 Settings panel: a `FASTING` row above `FAST ALARM`; the alarm row is drawn only while the
      feature is on. Turning the feature off cancels any scheduled fast alert.
- [x] P6.3 `ui/Footer.kt`: `footerSlots(panel, fastingFeatureOn)` — four slots (home, diary, quick add,
      settings) when off, five when on; four slots spread evenly across the bar at unchanged glyph
      size and bar height.
- [x] P6.4 Every route into the fasting page closes while it is off: footer slot, `Panel.FAST`
      navigation, and the home fasting block (hide it entirely).
- [ ] P6.5 Tests: slots four/five, home block hidden, no FAST route, toggling re-composes without a
      restart, an install from before the switch reads on.
- [x] P6.6 Note: `openspec/changes/wheel-and-fasting-off` specified the four-slot bar and was never
      implemented — this card implements it, with the even spacing and the second switch added.

## Card P7 — quick add grows

- [x] P7.1 Rows at least three grid units tall; leading glyph at least two grid units; label one type
      size up (`LightTextVariant.Subheading` or the closest existing size that keeps one line).
- [x] P7.2 Four meal rows in clock order plus the weight row; the clock's preselection unchanged; no
      explanatory copy added.
- [ ] P7.3 Record measured row height and glyph size on the emulator in the verdict.

## Card P8 — sweep and guard

- [x] P8.1 `grep -rn "fun cycle" tool/src/main/kotlin` returns nothing; every remaining set-valued
      control opens the P1 picker.
- [x] P8.2 `grep -rn "LightScrollBarPosition" tool/src` returns nothing; `sdk/` untouched
      (`bash scripts/check-sdk-pristine.sh`).
- [x] P8.3 No new dependency, permission or network call; no Material3; no rounded corner.
- [x] P8.4 `AGENTS.md`: record the picker as the one way to choose from a set (`ui/PickerScreen.kt`)
      and typing as the default way to enter an amount, so the next round does not reintroduce
      cycling.

## Gates

```bash
export PATH="/usr/sbin:/usr/bin:$PATH"
export ANDROID_HOME=$HOME/.local/share/light-tern-toolchain/android-sdk
export JAVA_HOME=$HOME/.local/opt/temurin21
bash scripts/check-sdk-pristine.sh
./gradlew :tool:testDebugUnitTest :tool:lightSdkValidateDependencies
./gradlew :tool:assembleRelease --no-build-cache -DlightSdk.unsigned=true \
  -DlightSdk.toolOnly=true -DlightSdk.abiFilters=arm64-v8a
npx -y @fission-ai/openspec@latest validate ui-choice-and-typing --strict
```

All 200 existing tests must still pass; new tests for P1.4, P2.5, P3.5, P4.4, P5.4 and P6.5 are
additions, not replacements.

## Emulator checks (record in the verdict, with measurements)

1. Settings: open the unit-system picker, pick a value, back out of another picker unchanged.
2. Add a food, tap the amount, type 50, save; then add another and reach 50 g with the stepper.
3. A food with several portions: the picker lists them all; pick the second.
4. Diary: plus opens search directly; the chevron expands without adding.
5. Fasting: page scrolls at normal type; window picker works.
6. Fasting off: four footer slots, evenly spaced; no fasting route; home block gone; back on restores.
7. Quick add: measured row height and glyph size.

## Out of scope

- `versionCode`/`versionName` in `tool/lighttool.toml` — the owner words that bump, not this card.
- Any `sdk/`, `plugin/`, `lint-rules/`, `builder/` edit.
- The listing and version docs, which are updated at the release gate.
