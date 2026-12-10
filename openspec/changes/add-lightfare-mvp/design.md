# Design — add-lightfare-mvp

## Shape of the app

Four screens, one stack, no tab bar (navigation on a wheel phone is a press, not a mode):

```
Home ─┬─ Diary (today) ─── Meal ─── Entry
      │        └── Add (search · barcode · custom) ─── Serving ─── Entry
      ├─ Days (previous days, copy forward)
      └─ Settings (units · body · goal · preset · fasting · water)
```

`Home` is the only screen with a hero number; everything else is a list with a footer action, matching
the Light design language already used in the owner's other tools.

## Home

```
TODAY ································· WED 7
1,240                                  ← remaining, 48 px
LEFT · 760 IN · GOAL 2,000             ← 10 px uppercase grey
───────────────────────────────────────
PROTEIN 82 / 140 G   CARBS 110 / 200 G   FAT 44 / 67 G   ← one line, three pairs
NET CARBS 96 G · UNDER 30? NO          ← only when the preset sets a ceiling
───────────────────────────────────────
MICROS · 12 OF 18 TRACKED
Iron            9.1 mg    51% of daily
Calcium         640 mg    64%
Vitamin C       41 mg     46%
…                                      ← wheel-scrolled, 3 visible
───────────────────────────────────────
WATER 1.2 / 2.5 L                      ← press adds one glass
FAST 12H 40M · EATS AT 18:40           ← press starts/stops
```

Micros are ranked by "% of daily value achieved"; unknowns sort last and read `unknown`, never `0%`.

## Diary

One day at a time, `‹ WED 6 · TODAY · THU 8 ›` as a single kicker line. Each meal is a section:
name, item count, kcal, and its entries (name, serving × unit, kcal). The footer carries
`Add to <meal>` and `Copy`. Empty meals still render, so the structure is predictable.

`Copy` opens a day picker and copies either one meal or the whole day into today, cloning entries with
their servings; it writes duplicates rather than references so editing history is safe.

## Units

Storage is grams and millilitres, always. `domain/Units.kt` owns every conversion and every rounding
rule, and is the only place a factor appears:

- mass: g, kg, oz (28.349523125 g), lb (453.59237 g)
- volume: ml, l, fl oz (29.5735295625 ml), cup (236.5882365 ml)
- servings: the food's own `serving_grams`, so "2 servings" is `2 × serving_grams` grams

Display rounding: kcal whole; grams whole at ≥ 10, one decimal below; sodium whole mg; vitamins one
decimal. Rounding is applied once, at the edge, never to a stored value.

## Targets

Deterministic, testable, and visible in Settings so nothing is magic:

```
BMR  = 10·kg + 6.25·cm − 5·age + (5 if male, −161 if female)
TDEE = BMR × {1.2 sed, 1.375 light, 1.55 moderate, 1.725 very, 1.9 extra}
goal = TDEE + (weekly_rate_kg × 7700 / 7)      // negative rate loses weight
```

Macro splits as percentages of the calorie goal, converted at 4/4/9 kcal per gram:
balanced 30/40/30 · high protein 40/30/30 · keto 25/5/70 · Mediterranean 20/45/35.
Keto additionally sets `net_carb_ceiling_g = 30`. Net carbs = carbohydrate − fibre, floored at 0.

Micronutrient targets come from a single embedded %DV table (18 entries), not per-user RDA maths.

## Data

Two databases, one writer each:

- `assets/foods.db` — read-only, built by `tools/build-foods-db/` from USDA SR Legacy (CC0):
  `foods(id, name, brand, category, serving_grams, serving_label)`,
  `nutrients(food_id, code, amount_per_100g)` with 18 codes, plus an FTS4 index on `name`.
  Opened with `createFromAsset` through the SDK's `buildDatabase`.
- `lightfare.db` — Room: `entries`, `days`, `custom_foods`, `barcodes(food_id)`, `water`,
  `fasts`, `settings` (single row), `targets` (single row, recomputed on change).

Barcode: local only. A scan looks up `barcodes`; unknown codes offer "link this code to a food", which
stores the pairing. No network, no bundled barcode pack in v1 — this keeps the APK small and avoids
ODbL obligations until there is a reason.

Export/import: one versioned JSON document (`{"schema":1,"exportedAt":…,"days":[…],"settings":…}`),
written through the SDK's file sharing, parsed with `kotlinx-serialization`; import is additive by id
and reports counts, never silently overwrites.

## Deliberately out

Label OCR (the owner wants it later), network search, exercise, goals by weekday, notifications,
HealthForge sync. Each is a later change with its own spec.

## Risks

- **Seed size.** SR Legacy is ~7,800 foods; the DB lands around 4–6 MB, which is fine for a tool but
  must be measured, not assumed.
- **FTS on a read-only asset DB.** SQLite FTS4 tables must exist inside the asset; the converter
  creates them so the app never migrates a read-only file.
- **Macro maths drift.** Percent-based splits do not always sum exactly to the calorie goal after
  rounding; the domain tests pin the accepted ±2 kcal tolerance and the UI shows the split, not a
  promise of exactness.
