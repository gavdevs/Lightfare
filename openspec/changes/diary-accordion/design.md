# Design: diary accordion

## Row anatomy

Collapsed:

```
BREAKFAST                       4 · 320 KCAL   ＋
```

Chooser open (the `＋` is its own target):

```
BREAKFAST                       4 · 320 KCAL   ＋
────────────
ADD FOOD
COPY FROM YESTERDAY             TUE 9 · 4 ITEMS
CANCEL
```

Open:

```
BREAKFAST                       4 · 320 KCAL   ＋
────────────
  Oatmeal            40 G · 150 KCAL      ›
  Blueberries        80 G · 45 KCAL       ›
  ...
  SKIP
────────────
LUNCH                           0 · 0 KCAL    ＋
```

- The whole left area of the row toggles the accordion; the `＋` is its own target and never
  toggles. It opens a compact chooser on that row: `ADD FOOD`, `COPY FROM YESTERDAY` with the
  previous day named and its item count, and `CANCEL`. Copy stays disabled when the previous
  day has nothing for the meal.
- Copying still confirms on `CopyScreen` with the source meal and item count before writing.
- Spacing between meal rows grows to at least two grid units, and an open meal adds a hairline
  above its item list — separation comes from space and rules, not boxes.
- Entries are one-line rows: name left, `amount · kcal` right, chevron. Selecting one opens the
  food detail from `food-details`.
- `SKIP` / `UNSKIP` stays on the open meal's footer line; the old `COPY TO TODAY` text link is
  gone because the row chooser owns copying.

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
