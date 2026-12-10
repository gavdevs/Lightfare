# Design: water as a scale of glasses

## What other apps do, and what fits a wheel

- WaterMinder / Waterlogged: tap a vessel (glass, bottle, mug) to add its volume, long-press to
  subtract. Works because the vessel sizes are visible and the tap target is the thing itself.
- Plant Nanny: one tap per drink with a character that reacts; funny, not precise.
- MyFitnessPal: `+1 cup` buttons plus a custom amount.

All three make the *amount* the primary control. The Light Phone adds a wheel, which is better
than tapping: a wheel is a natural scrubber, so water becomes a quantity you turn to, not a
button you mash.

## The section

```
WATER                              64 / 84.5 FL OZ
◍ ◍ ◍ ◍ ◍ ◍ ◍ ◍            ← one glyph per container to target
     ▔▔▔ cursor
TURN TO SET · HOLD FOR CUSTOM
```

- Eight glyphs for the default 2.5 L goal at 8 fl oz per glass (the glyph count derives from
  `goal / container`, clamped to 12; beyond that the row shows the overflow count as `+n`).
- Filled glyphs are drawn solid, empty ones at 1 dp outline, partial glasses at 40 % fill so a
  half glass is visible rather than rounded away.
- Turning the wheel while the section is focused moves a cursor along the glyph row and steps
  the total by one container. The number above updates per step, not per commit.
- Selecting a glass sets the total to that glass's index (five glasses = 40 fl oz), which makes
  over-counting a single correction rather than five presses backwards.
- `HOLD` opens the custom amount screen: container choice (8 fl oz glass, 16 fl oz bottle,
  custom millilitres) and direct numeric entry.

## Storage

One row per day:

```sql
water(date TEXT PRIMARY KEY, millilitres REAL NOT NULL, updated_at INTEGER NOT NULL)
```

The migration sums the existing append-only rows per date and rewrites them as one row, so
history is preserved. `setTotal(date, ml)` is idempotent, which is what a scrubber needs: the
wheel writes the same total repeatedly without inventing rows, and no adjustment can be
double-counted after a restart.

## Container size

`settings.water_container_ml`, default 250 ml (8.4 fl oz). Settings offers `GLASS 8 FL OZ`,
`BOTTLE 16 FL OZ`, `CUSTOM`. Changing it changes the step and the glyph count but never the
stored total.

## Display units

Storage is millilitres; display follows the unit system (`84.5 FL OZ` imperial, `2.5 L`
metric). Stepping is container-based, so the number moves by 8 fl oz or 250 ml — never by a
rounded metric conversion of an imperial step.

## Tests

- Stepping: +1 container = +250 ml; eight steps reaches 2.0 L; cursor and fill stay in sync.
- Jump: selecting glyph 5 from any total yields exactly five containers.
- Half glass: 125 ml renders a partial glyph and never rounds to a full or empty one.
- Overflow: 13 containers with a 12-glyph row shows `+1` and keeps counting.
- Migration: three legacy rows of 250 ml on one date become a single 750 ml row.
