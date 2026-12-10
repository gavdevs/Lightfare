# ui-round-4

## Why

A build after the approved round changed the home panel and quick add without the owner asking: the macro
percentages moved inside the energy bar, fasting stayed on home, the rhythm tightened, and the footer grew.
The owner's verdict: *"Everything about the homepage was almost perfect. I just wanted the fasting out of
it."* This change restores the approved home and applies only what he actually asked for.

## What changes

- **Percentages sit below the bar**, one per segment, centred under their segment, at `Detail`. Nothing
  inside the bar. The `SHARE OF MACRO ENERGY` caption is deleted.
- **Fasting leaves home entirely** — no section, no button, no word. The fasting page reached from the
  footer alarm is the only fasting surface.
- **The approved rhythm returns**: kickers `Detail`, macro values `Paragraph`, 0.6 grid units between
  rows, 0.4 from a header to its first row, two units at section boundaries. Nothing shrinks to fit.
- **The footer returns to its small height**: smaller glyph boxes, same stroke weight, and the bar does
  not resize when the left slot's glyph changes.
- **Quick add gains marks and a weigh-in**: every row that opens something carries a glyph in the
  footer's box, the search field gains its mark at the leading edge, and a `WEIGHT` row opens today's
  weigh-in. The weight write is one row per day and leaves the diary untouched.

## Impact

Affected specs: `home` (new delta here), `quick-add` (new delta here). Code: `ui/HomeScreen.kt`,
`ui/Common.kt`, `ui/Footer.kt`, `domain/HomeSection.kt`, `ui/AddScreen.kt`, `ui/WeightEntryScreen.kt`,
`ui/Glyphs.kt`, `ui/QuickAdd.kt`. Data: additive `weights(date, kg, created_at)` (schema v8). No network
or permission change.
