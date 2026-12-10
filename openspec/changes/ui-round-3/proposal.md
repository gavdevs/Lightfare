# ui-round-3

## Why

The owner reviewed the rebuilt home on his phone and approved it — *"the homepage looks so much better
now. I love the homepage. This is way better."* That layout is frozen. This change carries only the
follow-ups he raised in the same session, plus the structural correction that fasting is a page rather
than a section of home.

## What changes

1. **Top bar gets air.** The gear and title currently sit against the frame. Every panel that draws a
   top bar gets inset on all sides and a gap between the bar and the content below.
2. **Diary has no empty top bar.** The diary still renders a top-bar band with nothing in it, leaving a
   stripe of dead space above the day bar. The day bar becomes the first row.
3. **Water container is unit-appropriate.** Metric shows a 250 mL vessel; imperial shows 8 fl oz
   (236.6 mL). A round number in one system is never rendered as a ragged number in the other. Changing
   the unit system re-derives the container unless the user set a custom size.
4. **Water: tap logs, and custom entry is always visible.** Tapping a vessel logs and saves that many
   containers. A custom-amount entry sits on the section — no hold gesture, no hidden wheel.
5. **Fasting is a page.** Home loses its fasting section. The fasting page carries the timer, the
   window editor, the alarm and a history graph of recent fasts against the target. The footer's left
   slot at root is the alarm glyph and opens that page; on any panel above home it stays Back.
6. **Add-food loses its explanation copy.** The `SUGGESTED` / `PRESELECTED FROM THE CLOCK` text is
   deleted. The meal pre-selection stays.

## Impact

Affected specs: `home`, `navigation`, `water-scale`, `fasting`, `add-food`. Code: `ui/HomeScreen.kt`,
`ui/Footer.kt`, `ui/DiaryScreen.kt`, `ui/AddScreen.kt`, `ui/FastScreen.kt`, a new
`ui/FastingPage.kt`, `domain/HomeSection.kt`, `domain/WaterSettings` derivation. No schema change
beyond the existing water container field, no new permission, no network change.
