# Tasks: weight, height, custom plans, attribution

## 1. Weight

- [ ] 1.1 Additive `weights(date PRIMARY KEY, kg, created_at)` + migration + DAO.
- [ ] 1.2 Weight entry screen (decimal field, today fixed, `SAVE`), reachable from home.
- [ ] 1.3 Home section: latest, 7-day delta, 30-day line, goal rule, one-point state.
- [ ] 1.4 Backup carries weigh-ins; older backups import empty.

## 2. Height

- [ ] 2.1 Imperial display and editor as feet + inches (3–7 / 0–11), cm canonical.
- [ ] 2.2 Metric editor unchanged; round-trip test.

## 3. Custom plan

- [ ] 3.0 Goal editor: `LOSE` / `MAINTAIN` / `GAIN` plus a cycled rate (0.5–2.0 lb/wk);
      sign derived, never typed; `MAINTAIN` hides the rate.
- [ ] 3.1 `DietPreset.CUSTOM` with three percentages enforced to total 100.
- [ ] 3.2 Remaining-percent feedback while editing; refuse invalid saves.
- [ ] 3.3 Macro targets follow the split; kcal maths untouched.

## 4. Attribution

- [ ] 4.1 `settings.food_source` (BUNDLED_USDA default) with one credit constant per source.
- [ ] 4.2 Credit rendered on the add screen above the footer.

## 5. Verification

- [ ] 5.1 Unit tests: same-day replace, delta selection, height round trip, split validation,
      credit mapping.
- [ ] 5.2 Gates: `:tool:testDebugUnitTest`, `:tool:assembleDebug`,
      `:tool:lightSdkValidateDependencies`, `openspec validate --strict`.
- [ ] 5.3 Device: log 182.4 lb, see it on home with the goal rule; set height 5 ft 10 in;
      choose a 30/40/30 custom plan; see the USDA credit on add.
