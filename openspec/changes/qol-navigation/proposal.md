# Navigation, quick add and meal skipping

## Why

Diary is a dead end: the panel replaces the whole tool and the phone has no back button, so
the only way out is killing the app. The owner also wants a centre `⊕` on the home bar that
opens add-food directly with a meal target, and the ability to mark a meal skipped.

## What changes

- One persistent footer on every panel: left slot, centre `⊕`, right slot. The left slot reads
  `FAST` on Home and `HOME` everywhere else, so no panel requires a system back gesture.
- `⊕` opens add-food with a meal picker (default = meal by clock), saving into that meal.
- Diary meals gain `SKIP` / `UNSKIP`, stored per date + meal.

## Impact

- Capabilities: `navigation`, `meal-quick-add` (new).
- Data: one additive table `meal_skips(date, meal, created_at)`.
- No network, no new dependency.
