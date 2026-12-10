# Bars that read as data: calories, macro legend, net-carb gauge

## Why

Two bars on home look like rules between sections rather than measurements. The calorie rail has
no more presence than a divider, and the three-segment macro bar has nothing linking a segment
to a row — the owner could not tell it was the macro split at all.

## What changes

- The calorie rail becomes a real measurement: taller, inset from the section edges, a visible
  track, a goal tick, and at least two grid units of air above and below.
- Each macro row gains a leading marker whose shade matches its segment in the bar, so the bar is
  legible without a caption. Segments carry their percentage of the day's macro energy.
- The macro bar and the net-carb line are separated by at least two grid units.
- Net carbs get their own gauge against the ceiling, since this plan is keto.

## Impact

- Capability `home-macro-bars` (new). `HomeScreen`, `ui/Common.kt` (rail and legend primitives).
- No schema change, no network, no new dependency.
