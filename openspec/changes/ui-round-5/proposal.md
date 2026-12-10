# ui-round-5

## Why

The footer has been a per-panel map: at root it showed fasting / add / diary, and every panel above root
rearranged the same three slots. The owner wants one bar that never moves, so navigation stops being a
per-screen decision: *"lets update the bottom bar so that it goes like this — home, fasting, quick add,
library, settings. Then the back button can be on all pages at the top left. The bottom bar won't be
dynamic except for viewing an added item in a meal."*

## What changes

- **One fixed footer, five slots**, left to right: home, fasting, quick add, library, settings. Same on
  every panel. Same glyph size as today (1.5 grid units), same bar height (3 units) — nothing shrinks to
  make room.
- **Back becomes a top-left control** on every panel above home, replacing the footer's back slot. On the
  logged-item view the same control is the cancel: it leaves without saving.
- **The only dynamic footer is the logged item**: trash at the left, check-in-circle at the right. No
  other panel changes its slots, and no panel duplicates those actions inside itself.
- **Library is a panel of its own**: the food library — saved foods, the bundled catalogue and Fat Secret
  in one search, plus barcode. Quick add stays the meal-and-weight panel.
- **The diary opens from home**, since it no longer has a footer slot: the day-and-energy block on home is
  the way into today's log.
