# search-order

## Why

*"Order the Fat Secret options before any of the other APIs, because Fat Secret is typically a lot more
accurate in terms of its searches, especially if we're going to be doing barcode."*

Today the app does not order anything: when Fat Secret answers, `remote?.search(query) ?: foods.search(query)`
**replaces** the bundled catalogue, so the owner never sees both. When Fat Secret fails, he sees the bundled
foods only. That makes "prefer Fat Secret" impossible to express and hides the owner's own saved foods behind
whichever branch ran.

This also closes the old complaint in reverse — the earlier note that "Fat Secret results bury bundled USDA
foods" was waiting on the owner's preference. He has now given it: Fat Secret first.

## What changes

- **One merged list, ordered by trust**: the owner's own foods first (his data, few, re-logged often), then
  Fat Secret, then the bundled USDA catalogue. Each source keeps its own relevance order inside its block.
- **Fat Secret is the barcode authority**: a scan asks Fat Secret first, then the local barcode map, then says
  plainly that it does not know the code.
- **Credit stays per row**, so a mixed list still says which rows are Fat Secret's and which are USDA's.
- **Nothing is hidden**: a Fat Secret failure leaves the bundled and custom foods in place with the existing
  notice, and a thin result set from Fat Secret does not suppress better bundled matches.
