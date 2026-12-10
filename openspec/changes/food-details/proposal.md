# Food details with amount editing

## Why

Tapping an entry today opens a quantity editor and little else: no nutrient table, no source,
no serving conversions, and `MealScreen` only routes the tap when the day is today — so past
days are read-only for no stated reason. The owner wants to tap "Natural Creamy Peanut Butter"
and see everything about that food and change the amount.

## What changes

- The entry screen becomes a food detail: identity, provenance, full nutrient table with %DV,
  serving equivalents, and the amount editor with a live recalculation preview.
- Entry taps work on every date, not just today.
- Delete stays, with its existing confirmation.

## Impact

- Capability `food-details` (new). Extends `EntryEditScreen`, `MealScreen`, `DiaryScreen`.
- No schema change, no new dependency, no network.
