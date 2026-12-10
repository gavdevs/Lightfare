# Design: food detail and amount editing

## The screen, top to bottom

```
NATURAL CREAMY PEANUT BUTTER            ← name, 2–3 lines allowed
SNACKS · THU 10 · 16 G                 ← meal · date · amount
─────────────────────────────────────
100  KCAL                              ← entry totals, live with the amount
P 4 G · C 3.5 G · F 8 G                ← entry macros, live
─────────────────────────────────────
AMOUNT
  16 G            [ − ] [ + ]
  = 1 SVC        [ UNIT ]
─────────────────────────────────────
NUTRITION (PER 100 G)                  ← the whole food, not the entry
  CALORIES        588      29%
  PROTEIN         25 G     ...
  FAT             50 G
  – SATURATED      6 G
  CARBOHYDRATE    20 G
  – FIBRE          6 G
  – SUGARS         4 G
  NET CARBS       14 G
  SODIUM          ...
  ... all twelve micronutrients, unknown rows read `unknown`
─────────────────────────────────────
SOURCE  USDA FOODDATA CENTRAL
[ DELETE ]                             ← confirm before acting
```

## Amount model

Grams are canonical; units are a display choice. The editor exposes `−`/`+` on the current
unit, `UNIT` cycles g → oz → serving (serving uses the food's `serving_grams`), and the
detail block above recalculates from the pending quantity before save — the number changes
while you turn the wheel, not after. `SAVE` is the only commit; leaving without saving keeps
the stored entry.

For an entry created from a custom food ("quick" items) the nutrition block shows the custom
food's stored values and the same amount controls.

## Past days

`MealScreen` currently gates the tap on `date == today`. Detail and amount editing apply to
any date the diary can show; only the *add* action stays today-limited, because a food is
added to a day you are looking at and there is no reason to forbid correcting yesterday.

## Source line

The detail shows where the numbers came from: `USDA FOODDATA CENTRAL`, `CUSTOM FOOD`, or
`LABEL` for a scanned/labelled item. This is the honest per-item counterpart to the add
screen's provider credit.

## Tests

- Unit conversion round trip: 16 g → 0.56 oz → 1 serving of 16 g → back to 16 g.
- Live recalculation: doubling grams doubles every amount and leaves %DV consistent.
- Missing nutrient renders `unknown` and is never drawn as 0.
- Past-date entry opens for editing; `add` remains today-only.
