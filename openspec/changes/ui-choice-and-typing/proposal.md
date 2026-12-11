# ui-choice-and-typing

## Why

Owner feedback, 2026-12-11, on using 0.2.2 by hand:

> any style of choice in the app that is like that, where you tap and it cycles through, needs to be
> some sort of dropdown or picker … Maybe you click on it, and it's like a whole page thing pops up
> with a list of the options, and then you click on it, and it chooses it.

> when I'm adding the amounts … I have to sit there and hit the plus and minus buttons. I can't just
> click on the amount and type it out … the increments are very small: if I'm trying to go from 100 to
> 50 g, it goes in 0.25 increments, so I have to click it 200 times.

> bring back all serving types, not just the first one … one steak, one pork chop, one chicken nugget
> … If we go to a full-page selector, a full-page list with centered text, so it looks very
> Lightphone-esque, then I think it'll be good.

> the plus and minus icons next to the number … are super tiny. They're hard to press … the default
> action [should be] clicking and updating with the keyboard.

> the fasting menu needs a little bit of an update. It looks like it got squished to try and fit on a
> single page.

> in settings … I want to be able to turn off and on fasting in general … If we turn off fasting, I
> want the alarm clock icon to be removed, so that it's just the 4 … make sure the spacing is equal
> between them.

> the dropdown arrow on the accordion for the diary page, being right next to the plus icon, makes it
> a little hard sometimes. I'll click on the arrow, and I accidentally hit the plus.

> For the plus icon on the diary, instead of dropping down to add food and a copy from yesterday, what
> I would prefer is for it to automatically open up the add food screen … but then have a button there
> that says "Copy from yesterday."

Three separate problems sit behind that list, and they share one cause: the app grew a single
interaction — *tap the value to cycle it* — and reused it everywhere, because it is cheap to write. It
is not cheap to use. Cycling hides the option set, makes the far end of a list unreachable, and turns
a precise amount into a counting exercise.

## What changes

- **One reusable picker, used by every set-valued control.** New `ui/PickerScreen.kt`: a full-page
  panel, its own top bar carrying the row's title and the standard back control, then the options as
  full-width rows of centred text, the current one marked, hairlines between. Tapping a row selects it
  and returns to the caller; back returns without changing anything. Every place that today cycles —
  the eight settings rows, the fasting window, the food's unit list in add and in the logged-item view
  — opens this picker instead. `fun cycle*` disappears from `ui/`.
- **Every USDA portion is reachable and named.** The catalogue already stores the household measures
  (`portions`, `FoodPortion(label, grams)`), and `EntryDetail.unitChoices` already appends them after
  grams, ounces and serving. They were unreachable in practice because cycling only ever showed one at
  a time and the add flow only ever showed the serving. The picker lists them all, each reading
  `1 PORK CHOP - 85 G`.
- **Type the amount; step it only if you want to.** Tapping the amount opens the SDK's text entry
  (`editText`, the same call settings already uses for age and the fasting window) with the current
  number filled in and `SET` to commit. `−`/`+` stay, with a hit area of two grid units per side and a
  bigger glyph, and with coarser steps: grams move 5, ounces and servings move 0.5, a portion moves 1.
  Typing is the default path in both the add flow and the logged-item view.
- **The fasting page stops being squished.** It becomes a scrolling column at normal type sizes, and
  its window choice becomes a picker.
- **Fasting becomes a feature you can turn off.** Settings gains a `FASTING` row above the alarm: with
  it off the fasting page is unreachable, the alarm is not scheduled, the home fasting block is gone,
  and the footer draws the remaining four slots spread evenly across the bar.
- **The diary's chevron and plus stop sharing an edge.** The chevron moves to the leading edge of the
  meal row, before its name; the plus stays at the trailing edge, at least one grid unit away.
- **The plus goes straight to food search.** The inline chooser (`ADD FOOD` / `COPY FROM YESTERDAY`)
  is deleted. The plus opens the add screen for that meal, and `COPY FROM YESTERDAY` becomes a row on
  that screen, shown only when yesterday's same meal has entries.
- **Quick add grows into its space.** Its rows, glyphs and labels get bigger; nothing else about it
  changes.

## What does not change

No screen loses a capability. Storage stays canonical grams, every conversion stays in `domain/Units`,
missing stays null, and the maths stays pure and tested. No new dependency, no new permission, no new
network path, no Material3 component, no rounded corner. `sdk/` stays byte-identical to upstream
v0.4.2 — the picker is tool code, like `FareScroll`.
