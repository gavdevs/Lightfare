# Tasks: fasting opt-in, alert, custom net-carb ceiling

## 1. Data

- [ ] 1.1 `settings` gains `fasting_enabled` (default 0) and `net_carb_ceiling_g` (nullable).
- [ ] 1.2 Room version bump + additive migration; migration test reads a previous-version row.
- [ ] 1.3 Backup payload carries both fields; importer defaults fasting off when absent.

## 2. Ceiling

- [ ] 2.1 `Presets.defaultCeiling(preset)` — keto 30 g, others null.
- [ ] 2.2 Effective ceiling = custom override, else preset default.
- [ ] 2.3 Home net-carb line: `UNDER n G` / `OVER n G` / plain value when no ceiling.

## 3. Fasting off by default

- [ ] 3.1 Home section list excludes FASTING when disabled (no placeholder).
- [ ] 3.2 Settings: on/off toggle.
- [ ] 3.3 Settings: window picker 12/14/16/18/20 + custom 1–23 h.
- [ ] 3.4 Disabling while a fast is open closes it at `now` and cancels its alert.

## 4. Alert

- [ ] 4.1 `POST_NOTIFICATIONS` in `lighttool.toml`; `capabilities = ["alerts"]`.
- [ ] 4.2 Schedule `fast-<id>` at start + window on start.
- [ ] 4.3 Cancel on early end, on disable, and reschedule on window change.
- [ ] 4.4 `LightEntryPoint.onAlert` dismisses without ending the fast.
- [ ] 4.5 Permission refused: fasting still works; settings shows `NOTIFICATIONS OFF · NO ALERT`.

## 5. Verification

- [ ] 5.1 Unit tests: ceiling resolution, alert time maths, cancel/reschedule, off-state section list.
- [ ] 5.2 Gates: `:tool:testDebugUnitTest`, `:tool:assembleDebug`,
      `:tool:lightSdkValidateDependencies`, `openspec validate --strict`.
- [ ] 5.3 Device: default install shows no fasting; enable 16 h; start; `scheduledAlertIds`
      contains `fast-<id>`; disable cancels it; custom 45 g ceiling changes the home line.
