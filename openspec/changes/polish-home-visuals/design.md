# Design: home and diary visual pass

## The gutter is the regression, not a taste problem

`LightScrollView` pads its content by `scrollBarGutterUnits(position)`: `Outside` reserves
2 grid units (30 dp) on the right, `Inside` reserves 0. Panels are inset 1 unit (15 dp) on the
left. That is the exact 30 dp-vs-15 dp asymmetry the owner saw, and it is why the right side
looks short — the bar is always drawn when content overflows, with no opt-out.

So the fix is not a magic number: add `None` to `LightScrollBarPosition` (gutter 0, no
drawing) and use it everywhere. Wheel/key focus scrolling keeps working because the scroll
container is untouched.

## Layout contract

- One inset constant, `PANEL_INSET_UNITS = 1f` (15 dp), applied left **and** right on every
  panel. No panel-local numbers.
- Sections are flush to both insets and separated by hairline dividers, not boxes.
- Every value that can change lives on the 15 dp vertical rhythm.

## Home order (top to bottom)

1. **Remaining** — hero number (kcal left today), bar to goal, "of 2400 kcal".
2. **Macros** — three rows of `PROTEIN / CARBS / FAT`, each `value g` right-aligned plus a
   proportional 3-segment bar showing each macro's share of the day's macro mass.
3. **Water** — icon, `1.2 / 2.5 L`, eight discrete blocks (one per 250 ml glass by default),
   `+ ADD` on the section's right edge.
4. **Fasting** — icon, elapsed `14h 20m`, target and eat-window clock, thin progress line;
   tap enters the fast screen.
5. **Micronutrients** — `MICRONUTRIENTS · 7 OF 12 TRACKED`, then the ranked rows
   (`%DV` + amount), unknown rows rendered as `unknown`, never 0.
6. **Last 7 days** — sparkline of daily kcal (1 dp polyline, goal rule at the hero's goal),
   today's point marked.

## Icons

`LightIcons` has no water drop and no calorie/nutrient glyph. Rule: use an SDK icon when one
matches (`FAST` for fasting, `ALARM` for the eat window, `LIST` for the diary, `ADD`, `STAR`,
`SEARCH`, `SETTINGS`), and draw local 1 dp-stroke glyphs for the rest in `ui/Glyphs.kt`
(drop, flame, leaf, clock). Glyphs are Canvas paths on a 15 dp box — no image assets, no
font icon dependency, no emoji.

## Visuals that must be real

Every bar reads from the same `DayTotals` the text reads from. No decorative mock values:

- Macro bar segments: `protein*4 / (protein*4 + carbs*4 + fat*9)` by energy, hairline gaps.
- Water blocks: `floor(ml / glassMl)`, partial glass drawn at 40 % height in secondary.
- Fasting: `min(elapsed / target, 1)`; over-target keeps the line full and flips the label.
- Sparkline: seven daily kcal totals, y normalised against `max(goal, maxDay)`; a day with no
  entries is a gap, not a zero.

## Typography

Hero 44 dp light; section values 24 dp; labels 10 dp caps at 60 % content colour; units 10 dp
next to the number. Nothing else on the panel: no sentences, no help text, no empty-state
paragraph beyond one line.

## Risks

- Removing the bar removes the touch-drag affordance. Accepted: the phone's wheel is the
  primary input and the SDK already maps it; the panel keeps `verticalScroll`.
- Sparkline is the first multi-day read on Home; it uses the existing DAO (no new query shape).
