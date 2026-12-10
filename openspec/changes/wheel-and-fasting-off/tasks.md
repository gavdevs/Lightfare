# Tasks — wheel-and-fasting-off

Two small, independent changes. Neither touches the diary, the plan, or the clean/agent split.

## Card W1 — the wheel stops touching water

- [ ] W1.1 Delete home's `onKeyDown`/`onKeyUp` wheel handling: no `WheelKeys.of` on home, no
      `wheelNotch(±1)`, no wheel press opening the custom amount.
- [ ] W1.2 Sweep every other panel for wheel handlers; only the weight editor may keep one if the owner
      needs it for entry, and if it does it must change nothing until that editor is open.
- [ ] W1.3 `domain/Water.kt`: remove the wheel-step helper and its tests; keep the tap path.
- [ ] W1.4 Confirm the wheel reaches the system on home: brightness changes while the app is in front.
- [ ] W1.5 Tests: a wheel event on home changes no water; a container tap still does.

## Card W2 — no fasting slot when fasting is off

- [ ] W2.1 `footerSlots` takes `fastingEnabled`; with it false the row is four slots
      (home, diary, quick add, settings) and no `FASTING`.
- [ ] W2.2 Every route into the fasting page is closed while fasting is disabled — footer, any panel's
      control, and any leftover reference.
- [ ] W2.3 Toggling the setting in settings re-composes the bar without a restart.
- [ ] W2.4 Tests: four slots when off, five when on, and no fasting route while off.

## Gates

```bash
export PATH="/usr/sbin:/usr/bin:$PATH"
export ANDROID_HOME=$HOME/.local/share/light-tern-toolchain/android-sdk
export JAVA_HOME=$HOME/.local/opt/temurin21
./gradlew :tool:testDebugUnitTest :tool:assembleDebug
npx -y @fission-ai/openspec@latest validate wheel-and-fasting-off --strict
```

## Device checks

- Wheel on home: brightness moves, water does not. Reported from the owner's own hand, not a dump.
- Fasting off: four slots; fasting on: five.
