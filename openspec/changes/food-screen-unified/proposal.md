# food-screen-unified

## Why

Owner, 2026-12-11: *"when I click onto a food to get its details after I've already added it, it
should be the same exact screen as when I'm adding a new food … It should be reused. Completely
reused. Right now it doesn't get reused."*

The add flow and the logged entry still render the same food two ways: `AddScreen`'s serving panel and
`EntryEditScreen`'s detail panel disagree on order, on geometry, on whether the amount carries its unit
and on whether a per-100 g table is drawn at all. A read-only review of `factory/ui-detail` found it and
put the requirement back out of that change, where it had been claimed but not built.

This change is card G3 on the `lightfare` board (`t_cdd51d78`, blocked awaiting the owner's go).

## What changes

- One food screen file serves both uses.
- Adding from search lands on it with an add action; opening a logged entry lands on it with trash and
  save.
- `AddScreen` and `EntryEditScreen` keep their own view models for search and for the entry, but the
  panel itself is one composable and one geometry.

## Open question, recorded

`WeightEntryScreen` draws its own `-` / `+` as text. That predates the amount band and it is not this
change's to settle: either the weight stepper moves onto the band, or the band's "only stepper" rule is
written as a food-screen rule. The owner decides; until then the food-details delta claims only the
food screens.

## Out of scope

Search, the picker, typography, navigation, storage, the SDK.
