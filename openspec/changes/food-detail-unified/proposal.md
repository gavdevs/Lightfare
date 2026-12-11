# food-detail-unified

## Why

The owner used 0.3.0 on the phone for twenty minutes and rejected three of its decisions, in his words:

> the shared picker, I don't like. It needs more space, and it doesn't need lines … it looks very
> similar to the Lightphone home screen … Maybe more centered, larger text. The selected one uses a
> right icon that's an unfilled circle, or maybe it can be underlined.

> I have to click on the amount exactly in order to get the thing to pop up. That doesn't work well.
> The plus and minus icons: now the plus is too big, and the minus is too small. They're too close to
> the amount text, and if I try to hit the amount text, I might actually hit one of the icons.

> when I click onto a food to get its details after I've already added it, it should be the same exact
> screen as when I'm adding a new food … It should be reused. Completely reused. Right now it doesn't
> get reused.

> when I search for a food, remove the barcode button so that I have more room to see my options.

> the quick add screen: that size of text is a lot closer to what I want … That's more like what I'm
> looking for. The spacing is better. However, I still think we should make it look more like the
> Lightfare homepage.

> let's give some extra space below the fat on the homepage, above the bar, because it's sitting way
> too close to fat.

The picker was built to a spec that named centred rows and hairlines; the hairlines read as a form, not
as the phone's own list. The amount control was built from text glyphs, so `-` and `+` are the same
font size and nothing like the same ink — the plus is roughly twice the minus. And the add flow kept
its own copy of the food detail, which is why the owner can see the same food laid out two ways.

## What changes

- **The picker becomes a page of spaced, large, centred labels.** No hairlines, no bullet. Rows at
  quick-add height with quick-add type, the selected row marked by an unfilled circle at the trailing
  edge (the same mark the phone's own lists use), and enough space above the first row that the page
  reads as a list rather than a form.
- **The amount row is rebuilt around a typing target, not a glyph.** A drawn minus and a drawn plus:
  same length, same stroke, drawn geometry rather than text, so they cannot differ. The whole middle
  band between them is one control that opens the number editor; the number sits centred in it, clear
  of both marks. No other stepper exists in the app.
- **One food screen.** The layout the owner approved for an existing entry — title, meal and amount,
  energy, macros, amount control, unit, per-100 g table, source — becomes the only food screen. Adding
  a food from search lands on it with an add action; opening an entry lands on it with trash and save.
  One file, one set of spacings, two footers.
- **Search gives its width to results.** The barcode button leaves the search row; the empty-query
  state offers barcode scanning instead, so a barcode is reached by clearing the field, exactly as the
  owner described.
- **Home's macro bar drops away from fat.** The bar moves down by at least one grid unit.

## What does not change

Storage, maths, tests, the catalogue, the network rule, the fasting switch, the picker's role as the
only way to choose from a set, and the SDK's four read-only trees. The quick-add panel is the sizing
reference, not a target: it keeps its current geometry.
