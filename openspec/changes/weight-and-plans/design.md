# Design: weight, height, custom plans, attribution

## Weight

`weights(date TEXT PRIMARY KEY, kg REAL NOT NULL, created_at INTEGER)`. One weigh-in per day;
logging again replaces that day's value (a re-weigh is a correction, not a second point).
Kilograms canonical, display in the settings unit system.

Home section (below the week strip, above micronutrients — body before detail):

```
WEIGHT                182.4 LB
  0.9 LB DOWN · 7 DAYS     GOAL 154.3
  [30-day line with goal rule]
```

- Deltas compare against the most recent weigh-in at least 7 days older; fewer than two points
  reads `—` and draws no line.
- The goal rule uses `settings.goal_weight_kg`, not the calorie goal.
- Entry is a screen with a decimal numeric field and today's date fixed; the footer gives the
  exit, `SAVE` writes.

## US height

`height_cm` stays canonical. In imperial the settings row shows `5 FT 10 IN` and the editor
offers two fields, feet 3–7 and inches 0–11; 71 in rounds to 180 cm on save. Metric keeps the
centimetre field. No new column.

## Custom plan

`DietPreset.CUSTOM` joins the four presets. Selecting it opens three percentage fields
(protein, carbohydrate, fat); the editor refuses to save unless they total 100, and states the
remainder (`PROTEIN 30% · LEFT 70%`). Kilocalories continue to come from the settings maths
(Mifflin–St Jeor × activity × goal rate), so a custom split never invents calories. The custom
net-carb ceiling from the fasting change keeps priority over any preset default.

## Attribution

`settings.food_source` ∈ `BUNDLED_USDA` | `FATSECRET`, default `BUNDLED_USDA`. The add screen
footer renders the matching credit in 10 dp caps, secondary colour, flush left above the
footer bar. It is a single constant per source so there is no chance of showing a Fat Secret
credit while USDA rows are on screen — the credit follows the data, not the roadmap.

## Tests

- Weight: same-day replace, 7-day delta pick, <2 points draws nothing, unit conversion.
- Height: ft/in → cm → ft/in round trip at 5'10", 6'0", 5'2".
- Custom plan: 30/40/30 accepted, 30/40/40 refused, kcal unaffected by split.
- Attribution: source constant maps to exactly one credit string.
