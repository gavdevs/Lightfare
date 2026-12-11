# food-screen-unified — tasks

Card G3 (`t_cdd51d78`). Blocked until the owner says go.

## 1. One panel

- [ ] 1.1 Extract the entry detail panel (`EntryEditScreen.kt`, `DetailPanel`) into one composable that
      both flows render: name, kicker, energy HERO, macro line, amount band, equivalents, unit control,
      per-100 g table, source.
- [ ] 1.2 `AddScreen`'s serving panel is deleted; choosing a food from search opens the same composable
      with the add action in the footer.
- [ ] 1.3 The two flows keep their own view models; the shared panel takes state and callbacks only, so
      `changeQuantity` / `setQuantity` exist once.
- [ ] 1.4 A JVM or source guard fails if a second food panel composable appears.

## 2. Settle the weight stepper

- [ ] 2.1 Owner decision: route `WeightEntryScreen`'s `-`/`+` through the amount band, or write the
      band's "only stepper" rule as a food-screen rule. Record the answer in this change.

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
