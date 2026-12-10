# home-legibility

## Why

The home panel was compressed to satisfy a requirement nobody asked for: an earlier card brief
demanded the whole day fit one screen at 1080×1240. To meet it, type shrank, rows tightened, macros
were flattened into a single horizontal legend, water was reduced to an unexplained strip, and fasting
collapsed to a one-line "tap to start" that hides its alarm and its window. The owner rejected the
result on sight: *"everything just looks far too condensed… all the font is too small… all the spacing
is absolutely atrocious."*

Scroll is fine. Density is not. This change removes the fabricated one-screen constraint, restores a
readable scale, puts macros back in a vertical list, makes water explain itself, gives fasting back its
card with a visible alarm and an editable window, and stops hand-drawing navigation glyphs.

## What changes

- **No fit-one-screen rule.** Home is a normally scrolling panel with no scroll bar. Every section is
  laid out at a comfortable size and allowed to run past the fold.
- **Type scale floor.** Numbers use `Heading`; row labels and values use `Detail`; helper text is
  `Detail` lightened. `Superfine` is banned from the home panel — it exists for dense wheel rows only.
- **Vertical macros.** Protein, carbohydrate and fat each get their own row: shade marker, label,
  `amount / target`, percentage. The segmented energy bar stays, below the rows, with its percentages.
- **Water that explains itself.** Total and goal, one glass per container, a line naming the container
  size and glass count, and a hold hint — no unexplained strip of shapes.
- **Fasting as a card.** Remaining time, window, an alarm toggle and the start/end action all live in
  the card; the window is editable from the card, not only from Settings.
- **SDK icons only, smaller.** No hand-drawn house in the footer. `LightIcons` carries no home shape, so
  the home slot is removed rather than invented; back pops panel history and exits at root. Glyph size
  shrinks (stroke weight unchanged) so the bar takes less vertical space, and the title block's top
  padding comes down.

## Impact

Affected specs: `home` (new capability in this change). Affected code: `ui/HomeScreen.kt`,
`ui/Footer.kt`, `ui/Glyphs.kt`, `ui/Format.kt` if a size token is needed. No schema, no network, no
permission change.
