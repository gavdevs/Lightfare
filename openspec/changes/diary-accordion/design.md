# Design: diary accordion

## Row anatomy

Collapsed:

```
BREAKFAST                       4 · 320 KCAL   ＋
```

Open:

```
BREAKFAST                       4 · 320 KCAL   ＋
────────────
  Oatmeal            40 G · 150 KCAL      ›
  Blueberries        80 G · 45 KCAL       ›
  ...
  SKIP  ·  COPY TO TODAY
────────────
LUNCH                           0 · 0 KCAL    ＋
```

- The whole left area of the row toggles the accordion; the `＋` is its own target and never
  toggles (a mis-tap that opens the add flow must be cheap to escape, so it pushes add with
  the meal fixed).
- Spacing between meal rows grows to at least two grid units, and an open meal adds a hairline
  above its item list — separation comes from space and rules, not boxes.
- Entries are one-line rows: name left, `amount · kcal` right, chevron. Selecting one opens the
  food detail from `food-details`.
- `SKIP` / `UNSKIP` and `COPY` move onto the open meal's footer line; they were the actions
  that used to live on the retired meal panel.

## The retired panel

`MealScreen` stops being a destination. Its logic (list entries, add, skip, copy) is reused by
the accordion rather than duplicated, and the food detail keeps the only per-entry
destination. Nothing else in the app linked to it except the diary row, which now expands.

## State

Open/closed per meal per date, remembered for the session only. A freshly opened diary shows
every meal collapsed with the current meal (by clock) marked in the header kicker, so the first
tap is a deliberate choice rather than surprise expansion.

## Back

The footer from `qol-navigation` is unchanged: the diary already sits one level below home, so
its left slot is `BACK`, and the food detail inherits the same footer, same position.

## Tests

- Toggle: collapsed → open shows entries; open → collapsed hides them; `＋` does not toggle.
- Empty meal: open shows `EMPTY` (or `SKIPPED`), never an empty box.
- Row height and meal spacing assert against the grid constants, not magic numbers.
