## Why

The owner wants a real calorie and nutrient diary on the Light Phone III, usable for his own testing
first: calories, macros and micros at a glance, meals by day, previous days, copying a meal forward,
water and intermittent fasting, and settings that make units and goals explicit.

Two constraints decide the shape of this change:

1. **The app cannot hold a FatSecret key** (their credentials must be minted server-side from
   whitelisted IPs, and a Light tool's source is archived at build time). The owner rejected the
   Cloudflare proxy as the host. So v1 uses **no network at all**: a curated food database ships inside
   the APK, from USDA FoodData Central SR Legacy, which is public domain.
2. **This is a personal build first.** Submitting to the Tool Library is a later change, and the
   domain layer is written so the same code can move into HealthForge.

## What Changes

- New tool `dev.loosewire.lightfare` in a fork of `lightphone/light-sdk` v0.4.2, all product code in `tool/`.
- **Home**: calories remaining, protein/carbohydrate/fat, a micronutrient list, water, and the
  current fast — one wheel-scrolled panel, no tabs.
- **Diary**: today's meals (breakfast, lunch, dinner, snacks), entries with serving and unit, and
  previous/next day navigation.
- **Copy**: a meal, or the whole day, copied forward from any previous day, with a confirm step.
- **Add**: search the bundled database, scan a barcode, or create a custom food; then choose serving
  and unit.
- **Settings**: metric/imperial, height, weight, age, sex, activity, goal weight, goal rate,
  diet preset, water goal, fasting preset.
- **Diet presets**: balanced, high protein, keto (net carbs ≤ 30 g/day), Mediterranean — each sets a
  macro split and, for keto, a net-carb ceiling.
- **Fasting**: 16:8, 18:6, 20:4 and custom, started/stopped by hand, elapsed derived from timestamps.
- **Water**: quick adds in the configured unit, against a daily goal.
- **Data**: bundled read-only `foods.db`; user data in `lightfare.db`; versioned JSON export and import.
- **Units**: canonical grams/millilitres in storage, converted at render through one module; servings
  in g, oz, lb, ml, fl oz or "1 serving".

## Impact

- Affected specs: `nutrition-diary` (new capability).
- Affected code: new repository `Lightfare`; no changes to upstream SDK modules.
- Non-goals for this change: nutrition-label OCR, network food search, exercises and workouts,
  HealthForge sync, Tool Library submission, notifications.
