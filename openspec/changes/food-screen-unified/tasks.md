# food-screen-unified — tasks

Card G3 on the `lightfare` board. Owner said go on 2026-12-11.

## 1. One panel

- [ ] 1.1 Extract the entry detail panel (`EntryEditScreen.kt`, `DetailPanel`) into one composable that
      both flows render: name, kicker, energy HERO, macro line, amount band, equivalents, unit control,
      per-100 g table, source.
- [ ] 1.2 `AddScreen`'s serving panel is deleted; choosing a food from search opens the same composable
      with the add action in the footer.
- [ ] 1.3 The two flows keep their own view models; the shared panel takes state and callbacks only, so
      `changeQuantity` / `setQuantity` exist once.
- [ ] 1.4 A JVM or source guard fails if a second food panel composable appears.

## 2. Settle the weight stepper — decided by the owner

- [ ] 2.1 **Decided (owner, 2026-12-11):** the weight screen's text `-`/`+` moves onto the amount band.
      There is one stepper in the app and it is the band: drawn marks of equal length and stroke, the
      middle of the band opens the keyboard. No screen keeps a text-glyph stepper.

## Gates

```bash
export PATH="/usr/sbin:/usr/bin:$PATH"
export ANDROID_HOME=$HOME/.local/share/light-tern-toolchain/android-sdk
export JAVA_HOME=$HOME/.local/opt/temurin21
bash scripts/check-sdk-pristine.sh
./gradlew :tool:testDebugUnitTest :tool:lightSdkValidateDependencies
npx -y @fission-ai/openspec@latest validate food-screen-unified --strict
./gradlew :tool:assembleRelease --no-build-cache -DlightSdk.unsigned=true \
  -DlightSdk.toolOnly=true -DlightSdk.abiFilters=arm64-v8a
```
