# Fasting becomes opt-in, with a window of your choosing

## Why

Fasting is on by default today: every install shows a FASTING section with an 18:6 preset
the owner never chose, and the net-carb ceiling is locked to whatever the diet preset implies
(keto = 30 g). The owner wants fasting to be something you switch on, with your own window,
a notification when the window closes, and a net-carb number you set yourself.

## What changes

- `settings` gains `fasting_enabled` (default **false**) and `net_carb_ceiling_g` (nullable
  override of the preset default).
- Home renders the fasting section **only** when fasting is enabled.
- Settings gains: fasting on/off, window picker (12 · 14 · 16 · 18 · 20 h and a custom hour
  value), and a custom net-carb ceiling.
- Starting a fast schedules a `alerts`-capability notification at the moment the window
  completes; ending the fast early, disabling fasting, or changing the window cancels or
  reschedules it. `LightEntryPoint.onAlert` handles delivery.
- `POST_NOTIFICATIONS` is requested and `capabilities = ["alerts"]` is declared.

## Impact

- Capability `fasting-and-targets` (extends the existing diary behaviour; no new panel).
- Backups: the settings payload gains two fields, schema version bumped, older files still
  import.
- No network, no new dependency.
