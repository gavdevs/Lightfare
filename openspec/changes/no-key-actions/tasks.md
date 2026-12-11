# no-key-actions — tasks

Owner decision 2026-12-11: no wheel actions, no button actions.

## 1. Delete the wheel plumbing

- [x] 1.1 Delete `tool/src/main/kotlin/…/ui/WheelKey.kt` (`WheelKey`, `WheelKeys`,
      `WHEEL_NOTCHES_PER_STEP`).
- [x] 1.2 `ui/HomeScreen.kt`: remove the `onKeyDown`/`onKeyUp` overrides, the `KeyEvent` import,
      `HomeViewModel.wheelNotch`, the `wheelNotches` field and the comment describing home as the
      water scrubber. Nothing else on home changes.
- [x] 1.3 `ui/WeightEntryScreen.kt`: remove the `onKeyDown`/`onKeyUp` overrides, the `KeyEvent`
      import and `WeightEntryViewModel.wheelNotch`. The `−`/`+` controls, `step`, and typed entry
      stay byte-identical in behaviour.
- [x] 1.4 Sweep the remaining comments that promise wheel behaviour (`domain/Water.kt`,
      `domain/WeightEntry.kt`, `data/Daos.kt`, `data/DiaryRepository.kt`, `data/Entities.kt`) and
      reword them to the tapped control that actually does the work. No logic change.
- [x] 1.5 Sweep the on-screen hints too, because they promised the same thing: home's water line now
      reads `TAP SETS · HOLD FOR CUSTOM`, the weight hint `THE MARKS STEP 0.1 <unit>`, and the custom
      water line drops the wheel clause. A hint that names a control the app does not have is the same
      lie as the plumbing.

## 2. Prove it stays gone

- [x] 2.1 `ui/KeyActionsTest.kt` walks `tool/src/main/kotlin` and fails on any `KeyEvent`,
      `onKeyDown`, `onKeyUp`, `WheelKey` or `WHEEL_` reference.
- [x] 2.2 The domain tests for `Water.step` and `WeightEntry.step` pass unchanged — both functions are
      now reached only from tapped controls. `WeightEntryTest.theWheelClampsAtBothEnds` is renamed
      `theStepsClampAtBothEnds`; the assertions are untouched.

## Gates

```bash
export PATH="/usr/sbin:/usr/bin:$PATH"
export ANDROID_HOME=$HOME/.local/share/light-tern-toolchain/android-sdk
export JAVA_HOME=$HOME/.local/opt/temurin21
bash scripts/check-sdk-pristine.sh
./gradlew :tool:testDebugUnitTest :tool:lightSdkValidateDependencies
npx -y @fission-ai/openspec@latest validate no-key-actions --strict
grep -rn "KeyEvent\|onKeyDown\|onKeyUp\|WheelKey\|WHEEL_" tool/src/main/kotlin || echo "no key handling in the tool"
./gradlew :tool:assembleRelease --no-build-cache -DlightSdk.unsigned=true \
  -DlightSdk.toolOnly=true -DlightSdk.abiFilters=arm64-v8a
```
