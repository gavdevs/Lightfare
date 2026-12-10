# Design: navigation, quick add, meal skipping

## The dead end is structural

`DiaryScreen` renders as its own root panel and the Light Phone III has no hardware back, so
there is no exit affordance and no gesture fallback. The fix is chrome, not a gesture: every
panel keeps the same three-slot footer, and the left slot always means "leave this panel".

```
[ HOME | FAST ]        [ ⊕ ]        [ DIARY ]
```

- Home: `FAST` · `⊕` · `DIARY`
- Diary, Meal, Add, Settings, Fast, Weight, Copy, Entry edit: `HOME` · `⊕` · `DIARY`
- The centre `⊕` is a 3-unit circle with a 1-unit plus, sitting on the footer baseline; it is
  the only filled shape on the screen.
- Panels keep their own inside-panel actions (`BACK`, `SAVE`, `COPY`) above the footer; the
  footer never replaces a panel's primary action, it guarantees an exit.

## Quick add

`⊕` → meal picker first, then the existing add screen:

```
ADD TO
  BREAKFAST
  LUNCH          ← preselected by clock: 04–10, 10–15, 15–21, else SNACKS
  DINNER
  SNACKS
```

Picking a meal pushes the normal search/barcode flow with that meal fixed; the saved entry
lands in it and the flow returns to the panel the user came from. The existing per-meal `ADD`
inside Diary keeps working and skips the picker (the meal is already known).

## Skipping

`meal_skips(date, meal, created_at)` with a primary key on `(date, meal)`. Additive table, one
migration, no change to `entries`.

- Diary meal header gains `SKIP` when not skipped, `UNSKIP` when it is.
- Skipped meal renders `SKIPPED` in place of its macro bar, and its entries (if any) stay
  listed underneath — skipping is a statement about the meal, not a delete.
- Skipping an empty meal still writes the row: an intentionally skipped meal and a not-yet-logged
  meal must be distinguishable, and only the first is `SKIPPED`.
- Day totals are unaffected by skips.

## Tests

- Footer slots per panel: Home → FAST/HOME?, Diary → HOME (list assertion per panel constant).
- Meal-by-clock: 04:00→BREAKFAST, 12:00→LUNCH, 18:00→DINNER, 23:00→SNACKS, 02:00→SNACKS.
- Skip round trip: skip → `SKIPPED`, unskip → absent; entries survive both.
