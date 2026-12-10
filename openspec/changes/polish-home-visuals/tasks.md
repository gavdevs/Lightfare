# Tasks: home and diary visual pass

## 1. SDK: scroll bar opt-out

- [x] 1.1 Add `None` to `LightScrollBarPosition`; `scrollBarGutterUnits(None)` returns 0.
- [x] 1.2 `LightScrollView` skips bar composition and thumb drawing when position is `None`.

## 2. Shared chrome

- [x] 2.1 Single inset constant (1 grid unit) used left and right by every panel.
- [x] 2.2 `ui/Glyphs.kt`: one-unit-stroke drop, flame, leaf and clock glyphs on a 15 dp box.
- [x] 2.3 Every scrolling panel uses `LightScrollView(scrollBarPosition = None)`.

## 3. Home

- [x] 3.1 Hero: remaining kcal (≥ 44 dp), goal bar, "of N kcal".
- [x] 3.2 Macro rows with energy-share three-segment bar.
- [x] 3.3 Water section: icon, amount, eight blocks, add action.
- [x] 3.4 Fasting section: icon, elapsed, target, eat-window clock, progress line.
- [x] 3.5 Micronutrients: full-word header with tracked count, ranked rows, unknown preserved.
- [x] 3.6 Last seven days sparkline with goal rule and today marker; gaps for empty days.
- [x] 3.7 Section order exactly: remaining, macros, water, fasting, micronutrients, week.

## 4. Diary

- [x] 4.1 Meal rows lead with an icon and carry kcal plus a thin macro bar.
- [x] 4.2 No scroll bar; symmetric insets; day header keeps its navigation.

## 5. Verification

- [x] 5.1 Unit tests: macro energy shares, water block fill (incl. partial glass), fasting
      fraction, sparkline normalisation and gap handling.
- [x] 5.2 Order test: home sections appear in the required sequence.
- [x] 5.3 No `MICROS` standalone label anywhere; `MICRONUTRIENTS` present.
- [x] 5.4 Grep proves no panel passes a bar position other than `None`.
- [x] 5.5 Gates: `:tool:testDebugUnitTest`, `:tool:assembleDebug`,
      `:tool:lightSdkValidateDependencies`, `openspec validate --strict`.
- [ ] 5.6 Device check after install: screenshot home + diary, confirm no bar and equal gutters.
