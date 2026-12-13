# Tasks — sync-history

Depends on the server change `backfill-device-refs` (HealthForge migration 0010) being deployed: the
phone can ask for 31 days today, but a past day is only visible once the server gives its rows refs.

## 1. Window

- [x] `SYNC NOW` pulls 31 days (`from = today − 30`); the automatic foreground attempt keeps 7
- [x] one request, not 31; the day list arrives in a single `device.days` response
- [x] unit test: window constants per trigger, and that the automatic path never exceeds 7

## 2. Day pull

- [x] `SYNC DAY` on the diary day bar: drawn only when sync is on and the open day has no entries
- [x] reads `device.days` with `from = to = the open date`, applies the same five reconcile rules
- [x] reads `SYNCING` while in flight; one failure line on the existing sync row, no dialog
- [x] the control disappears once the day holds entries
- [x] wheel focus order: the day bar action is reachable and does not steal the date's press

## 3. Adopted rows

- [x] derive the per-100 g vector from totals and grams once, on adopt (`totals / grams * 100`)
- [x] store it so the entry's edit screen can recompute on a new quantity
- [x] `foodId` stays null; nothing looks the row up in the catalogue
- [x] test: adopt 30 g → edit to 45 g → nutrients scale, one queued push on the same ref

## 4. Verification

- [ ] on the device: DIARY → Monday 07 Dec → `SYNC DAY` → 25 rows appear, kcal matches the web
- [ ] the same day on the web and the phone agree row for row
- [ ] re-opening the day needs no second sync
- [ ] screenshot and `uiautomator` dump of the day bar with and without the control

## 5. Gates

```bash
export PATH="/usr/sbin:/usr/bin:$PATH"
export ANDROID_HOME=$HOME/.local/share/light-tern-toolchain/android-sdk
export JAVA_HOME=$HOME/.local/opt/temurin21
bash scripts/check-sdk-pristine.sh
./gradlew :tool:testDebugUnitTest :tool:lightSdkValidateDependencies
./gradlew :tool:assembleRelease --no-build-cache -DlightSdk.unsigned=true \
  -DlightSdk.toolOnly=true -DlightSdk.abiFilters=arm64-v8a
npx -y @fission-ai/openspec@latest validate sync-history --strict
```
