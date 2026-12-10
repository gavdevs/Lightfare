# Water becomes a scale of glasses

## Why

Water is logged by pressing `ADD` repeatedly, one glass at a time, with no sense of how much is
left and no way to correct an overshoot except more pressing. The owner wants a scale: visible
glasses, a wheel you turn, and the total following you.

## What changes

- The water section renders the day as a row of glass glyphs, filled to the current total.
- Turning the wheel over the section steps the total by one container (8 fl oz by default);
  the glyphs and the number update together.
- Selecting a specific glass jumps the total to that glass. A custom-amount screen covers
  bottles and partial glasses, and the last step can be taken back.
- Water is stored as one total per day instead of an append-only row per press.

## Impact

- Capability `water-scale` (new). `HomeScreen`, `SettingsScreen`, `data/WaterRepository`,
  `water` table (one row per date, additive migration that sums existing rows).
- No network, no new dependency.
