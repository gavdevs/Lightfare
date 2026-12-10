# Tasks — add-lightfare-mvp

Phased so the app is testable as early as possible. Card 1 = phases 1–3.

## 1. Foundation

- [x] 1.1 Replace `tool/src/main/kotlin/com/thelightphone/sample/` with `dev/loosewire/lightfare/`; keep the upstream `tool/build.gradle.kts` task set
- [x] 1.2 `tool/lighttool.toml`: id `dev.loosewire.lightfare`, label `Lightfare`, versionCode 1, versionName `0.1.0`, permissions `INTERNET`, `ACCESS_NETWORK_STATE`, `CAMERA`, capabilities `[]`, orientation `portrait`
- [x] 1.3 `domain/` pure Kotlin: `Units.kt`, `Targets.kt`, `Presets.kt`, `Nutrients.kt`, `Fasting.kt`, `NetCarbs.kt`, `DayTotals.kt`
- [x] 1.4 JVM tests for every domain function (conversions, BMR/TDEE/goal, splits, net carbs, fast elapsed, totals with null nutrition)
- [x] 1.5 Room schema + DAOs for entries, days, custom foods, barcodes, water, fasts, settings, targets; migration hook present from v1

## 2. Seed database

- [x] 2.1 `tools/build-foods-db/` (Python 3 stdlib): download USDA FoodData Central SR Legacy, map the 18 nutrient codes, emit `foods.db` with FTS4
- [x] 2.2 Measure the output; record size and food count in `tools/build-foods-db/README.md`
- [x] 2.3 Commit `tool/src/main/assets/foods.db` and open it with `buildDatabase(..., "lightfare.db") { createFromAsset("foods.db") }`-style configuration (two databases, no writes to the asset)
- [x] 2.4 Test: a known food returns the expected kcal and macros per 100 g from the shipped asset

## 3. First runnable slice

- [x] 3.1 Tool entry point + `LightScreen` navigation shell with Home → Diary → Meal
- [x] 3.2 Home: hero remaining kcal, macro line, micro list (3 visible, wheel-scrolled), water line, fast line
- [x] 3.3 Diary: today's meals, entries, day navigation, empty states
- [x] 3.4 Add: local search over FTS, serving + unit picker, write entry, back to the meal with the new row selected
- [x] 3.5 `:tool:assembleDebug` produces an APK; `:tool:testDebugUnitTest` green; dependency validator clean

## 4. Diary depth

- [x] 4.1 Copy a meal or a whole day forward from any previous day, with confirm
- [x] 4.2 Edit and delete an entry; servings in 0.25 steps, unit switch recomputes, never rewrites stored grams
- [x] 4.3 Barcode: scan via the SDK camera, look up, link-unknown flow
- [x] 4.4 Water: quick add in the configured unit, goal from settings
- [x] 4.5 Fasting: start/stop, preset windows, elapsed derived from timestamps, survives restart

## 5. Settings

- [x] 5.1 Units: metric/imperial global; per-food unit default
- [x] 5.2 Body: height, weight, age, sex, activity, goal weight, goal rate
- [x] 5.3 Diet preset: balanced, high protein, keto (≤30 g net carbs), Mediterranean; shows the resulting grams per day
- [x] 5.4 Water goal, fasting preset
- [x] 5.5 Export JSON via the SDK file share; import with a count-preview and additive merge

## 6. Acceptance

- [x] 6.1 Screen capture + `uiautomator dump` for Home, Diary, Meal, Add, Settings, judged on parsed bounds
- [x] 6.2 Cold start to Home under 2 s with the seed DB present
- [x] 6.3 No network calls in v1 (verify with the AIRPLANE check in AGENTS.md — logcat + no `INTERNET` use)
- [x] 6.4 Export → wipe → import reproduces identical day totals
