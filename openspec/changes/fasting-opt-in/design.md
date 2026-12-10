# Design: fasting opt-in, window alert, custom net-carb ceiling

## Settings shape

| column | type | default | meaning |
|---|---|---|---|
| `fasting_enabled` | INTEGER NOT NULL | 0 | whether fasting exists for this person at all |
| `fasting_preset_hours` | INTEGER NOT NULL | 16 | window length in hours, 1–23, user chosen |
| `net_carb_ceiling_g` | REAL NULL | NULL | user override; NULL means "use the preset default" |

Migration is additive (`ALTER TABLE ... DEFAULT`), so an install that already holds a fast in
progress keeps its history. `Room` version bumps by one; the migration test inserts a v(n-1)
row and reads it back.

## Fasting off means absent, not greyed

The home section is not rendered when `fasting_enabled = 0` — no "FASTING · OFF" placeholder,
no dead tap target. Settings owns the switch. Turning fasting **off** while a fast is open
closes that fast at `now` (history keeps the record), cancels the scheduled alert, and hides
the section. Silently discarding an in-progress fast is not acceptable; silently keeping an
invisible running fast is worse.

Turning it **on** does not start a fast. It only makes the section and the start action exist.

## The alert

`LightNotifications.schedule(id, triggerAtMillis, title, text)` already persists across reboot
and is delivered to `LightEntryPoint.onAlert`. Contract:

- id: `fast-<fastId>` — stable per fast, so re-scheduling replaces rather than duplicates.
- trigger: `startMillis + presetHours * 3_600_000`.
- title: `FAST COMPLETE`; text: `<n>h · EATING WINDOW OPEN`.
- scheduled on start; `cancel(id)` on early end, on disable, and on window change (then
  re-scheduled against the running fast's start if one is open).
- `onAlert` returns `true` for a fast alert after marking the fast complete... **no**: reaching
  the window is not the same as the user ending the fast. The handler dismisses the alert but
  leaves the fast open until the user ends it, so the elapsed clock keeps counting. Return
  `true` (delivered) without touching `fasts.end_millis`.
- Requires `capabilities = ["alerts"]` and `POST_NOTIFICATIONS`. If the permission is refused,
  the fast must still start and run — settings shows one line: `NOTIFICATIONS OFF · NO ALERT`.

## Net-carb ceiling resolution

```
effectiveCeiling = settings.net_carb_ceiling_g ?: Presets.defaultCeiling(dietPreset)
```

`Presets.defaultCeiling` keeps keto at 30 g and returns null for the other presets, so a
balanced plan shows no ceiling line at all. The home net-carb line renders three states:
`UNDER n G`, `OVER n G`, and (no ceiling) the plain net-carb value. Custom value input is
1–200 g, one decimal allowed.

## Window picker

Wheel-friendly list: `12:12 · 14:10 · 16:8 · 18:6 · 20:4 · CUSTOM`. Choosing custom opens the
existing numeric text entry with hours 1–23. Changing the window while a fast runs does not
retroactively complete it; it reschedules the alert from the fast's real start.

## Tests

- Ceiling resolution: override wins; keto default 30; balanced null.
- Alert time: start + hours; window change reschedules from the same start; disable cancels.
- Off state: home section list excludes FASTING; on state includes it.
- Migration: settings row from the previous version survives with `fasting_enabled = 0`.
