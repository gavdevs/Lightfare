# Tasks: diary accordion

## 1. Rows

- [x] 1.1 Collapsed meal row: name, item count, calories, add control.
- [x] 1.2 Expanded list of one-line entry rows (name · amount · kcal · chevron).
- [x] 1.3 Meal spacing ≥ 2 grid units; hairline above an open list; no boxes.

## 2. Behaviour

- [x] 2.1 Row toggles the accordion; the add control is a separate target and never toggles.
- [x] 2.2 Entry tap opens the food detail (from `food-details`).
- [x] 2.3 `SKIP`/`UNSKIP` and copy move onto the expanded meal; retire `MealScreen` as a
      destination and reuse its logic.
- [x] 2.4 Diary opens with all meals collapsed; the current meal is marked in the kicker.
- [ ] 2.5 Retire the page-level `COPY` bar; the meal row's action offers `ADD FOOD` and
      `COPY FROM <previous day>` with the source named before writing.
- [ ] 2.6 Drop the `DIARY` page title; the day bar with its chevrons is the first row of the panel.
- [ ] 2.7 Each meal row gets a disclosure chevron (down collapsed, up expanded) with a content
      description naming the meal and state.
- [ ] 2.8 Footer back performs a real back action: the app keeps a panel history and the left slot
      pops it, reading `HOME` only at the root (see `qol-navigation`).

## 3. Verification

- [x] 3.1 Unit tests: toggle behaviour, add control independence (the `Add` hit leaves the
      open set untouched), empty and skipped states, the current-meal kicker.
- [x] 3.2 Gates: `:tool:testDebugUnitTest`, `:tool:assembleDebug`,
      `:tool:lightSdkValidateDependencies`, `openspec validate --strict`.
- [ ] 3.3 Device: expand lunch, open a food, come back, add a food via the row's add control.
