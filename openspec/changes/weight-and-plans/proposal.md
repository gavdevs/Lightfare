# Body weight logging, US height, custom plans and the Fat Secret credit

## Why

The app tracks what goes in but not what the body does: there is no way to log a weight, so
there is no progress line to look at. Height is a single centimetre field, which is not how
the owner reads height in the US. The plan presets are fixed — your own macro split is not
possible. And the search surface needs to credit the food provider.

## What changes

- New `weights` table + weight entry screen; home gains a `WEIGHT` section with latest value,
  change over 7 days, a 30-day line and the goal-weight rule.
- Height: imperial shows and accepts `5 FT 10 IN` (ft 3–7, in 0–11), stored as centimetres.
- Diet plans gain `CUSTOM`: user-set protein/carbohydrate/fat percentages that must total 100.
- Add screen footer credits the active food provider (`FAT SECRET` when the Fat Secret source
  is selected, `USDA FOODDATA CENTRAL` while the bundled catalogue is active).

## Impact

- Capability `weight-and-plans` (new).
- Data: `weights(date PRIMARY KEY, kg, created_at)`, additive; settings gain `food_source`.
- No network in this change; the provider setting only selects which credit is shown.
