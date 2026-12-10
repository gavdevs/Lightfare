# Diary becomes an accordion

## Why

Reaching a food takes two hops (diary → meal → item) and the middle hop is a whole panel that
exists only to list entries and, currently, has no way out. The owner wants the items to open
in place, with more air between meals, and an add action on each meal row.

## What changes

- Diary meals collapse and expand in place; entries are listed under the open meal.
- More vertical space between meal rows.
- Each meal row carries its own add icon (`+`) that opens the add flow bound to that meal.
- Selecting an entry inside an open meal opens the food detail (amount editing).
- The separate meal panel is retired; its actions move onto the meal row.

## Impact

- Capability `diary-accordion` (new). `DiaryScreen`, `MealScreen` (retired), `EntryEditScreen`.
- No schema change, no network, no new dependency.
