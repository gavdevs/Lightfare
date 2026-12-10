# Tasks — search-order

## Card S1 — merge and order the sources

- [ ] S1.1 Replace `remote?.search(query) ?: foods.search(query)` with one merge: owner's foods, then Fat
      Secret, then the bundled catalogue, each block keeping its own order.
- [ ] S1.2 Deduplicate on name + brand, keeping the higher-trust row.
- [ ] S1.3 Keep per-row credit; the notice keeps explaining a missing Fat Secret.
- [ ] S1.4 A slow or failing remote source must not clear the local results already on screen.
- [ ] S1.5 Tests: three-source merge order; duplicate collapse; remote failure leaves local results;
      remote shortfall does not truncate the list.

## Card S2 — barcode, Fat Secret first

- [ ] S2.1 Scan path: Fat Secret, then the local barcode map, then unknown.
- [ ] S2.2 The unknown state shows the code and offers manual entry.
- [ ] S2.3 Tests: remote hit, local hit, both miss.

## Gates

```bash
export PATH="/usr/sbin:/usr/bin:$PATH"
export ANDROID_HOME=$HOME/.local/share/light-tern-toolchain/android-sdk
export JAVA_HOME=$HOME/.local/opt/temurin21
./gradlew :tool:testDebugUnitTest :tool:assembleDebug
npx -y @fission-ai/openspec@latest validate search-order --strict
```

## Device check

Search "peanut butter" with credentials present: Fat Secret rows above bundled ones, credit lines correct on
both. Then search with the network off: bundled rows remain with the notice.
