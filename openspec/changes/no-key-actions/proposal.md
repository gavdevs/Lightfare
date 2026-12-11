# no-key-actions

## Why

Owner, 2026-12-11: *"Let's get rid of the wheel actions on this app. I don't want any wheel actions.
Let's get rid of the button and wheel actions because they make no sense."*

The wheel belongs to LightOS, not to a diary. Home binds it to water — one detent is a whole
container — so a thumb looking for screen brightness quietly logs water instead. The weight screen
binds the same wheel to its value, and the wheel press opens a text editor. The project's own
`wheel-and-fasting-off` change already states *"the wheel does nothing in this app"*; the code never
caught up.

## What changes

- **The tool handles no hardware keys at all.** No `onKeyDown`/`onKeyUp` override anywhere in
  `tool/src/main/kotlin`, no `KeyEvent` import, no scan-code or `WHEEL_*` label table.
- **`ui/WheelKey.kt` is deleted** (`WheelKey`, `WheelKeys`, `WHEEL_NOTCHES_PER_STEP`).
- **Home's water scrubber goes**: `wheelNotch`, the notches counter and the wheel branch of
  `onKeyDown`/`onKeyUp` are removed from `HomeScreen`/`HomeViewModel`. Water moves only through the
  controls the owner taps — a container glyph, the custom amount, the day's water row.
- **The weight screen's wheel step goes**: its `onKeyDown`/`onKeyUp` overrides and
  `WeightEntryViewModel.wheelNotch` are removed. The on-screen `−`/`+` controls and the typed value
  keep working exactly as now.
- Domain functions stay: `Water.step`, `WeightEntry.step` and their tests are used by those tapped
  controls and by typed entry. Only their wheel comments change wording.

## Out of scope

- No change to any layout, to the navigation (`nav-menu`), or to what any control does on tap.
- No SDK change, no new dependency, no `versionCode` bump.
- Do not add a replacement gesture, long-press or shortcut for anything the wheel did.

## Impact

Two screens lose a key override; one file is deleted. Since the tool no longer consumes key events,
LightOS gets its own wheel behaviour back — including key-up, which `onKeyUp` used to swallow.

## Acceptance, on the phone

1. Turning the wheel anywhere in Lightfare changes nothing on screen.
2. Pressing the wheel anywhere in Lightfare opens nothing.
3. Water still changes by tapping a container or the custom amount; weight still changes by `−`/`+`
   or by typing it.
4. `grep -rn KeyEvent tool/src/main/kotlin` returns nothing.
