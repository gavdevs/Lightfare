# Build 0.3.0

The interaction round: every choice is a full-page list, and every amount can be typed.

## Choosing
Anything with a fixed set of answers — units, sex, activity, diet, goal rate, water container, fasting
window, and a food's own measures — now opens a full-page picker: centred rows, one per option, the
current one brighter. Tap to choose, back to leave unchanged. Nothing cycles on a repeated tap any
more.

## Amounts
Tap the number and type it. `−` and `+` stay, with a two-grid-unit touch target and coarser steps: 5 g,
0.5 oz, 0.5 serving, 1 portion. Going from 100 g to 50 g is one number, not two hundred taps.

## Every measure the food has
A steak, a pork chop, a chicken nugget: the catalogue's household portions are listed by name and
weight, not just the first. Choosing one holds its own gram weight.

## Fasting is yours to switch off
`FASTING` in Settings turns the whole feature off — no fast page, no alarm, no footer slot, and four
icons spread evenly instead of five. Turn it back on whenever.

The fasting page also stopped squeezing itself onto one screen, and the diary's plus now opens food
search directly, with `COPY FROM YESTERDAY` waiting there as a row.

225 tests pass; the release builds with Light's own command and flags.
