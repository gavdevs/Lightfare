# Tasks — fatsecret-opt-in

## Card P — the setting, the disclosure, the gate

- [ ] P1 `settings` gains `fatsecret_enabled INTEGER NOT NULL DEFAULT 0`, with the migration, the entity
      field, the backup map entry and the `DiaryRepository` setter that `fastingEnabled` already models.
- [ ] P2 Settings draws `FAT SECRET SEARCH` with `ON` / `OFF` in the same row style as the other toggles,
      plus one grey detail line under it (`OFF`: searches only the foods on this phone; `ON`: search text
      and barcodes go to Fat Secret).
- [ ] P3 Pressing the row while off opens the disclosure panel: title, the three items that leave, what
      they are used for, what never leaves, and a confirming control that is the only path to `ON`.
      Pressing while on stores `false` directly.
- [ ] P4 `RemoteFoodSearch` takes the setting and returns `FoodSearch(local, notice)` without calling the
      client when it is off; barcode returns the same refusal. No screen may call `FatSecretClient`
      directly, and a test asserts zero client calls when the setting is off.
- [ ] P5 Tests: default off after migration and after import; search with it off makes no call; barcode
      with it off refuses with the notice; disclosure does not store until confirmed; a cached remote food
      still resolves with it off.

## Card Q — the proxy build

- [ ] Q1 `tool/build.gradle.kts` gains `LIGHTFARE_API_URL` (build property or `~/.config/lightfare/api.env`,
      default `https://lightfare-api.loosewire.dev`), and the credential requirement becomes conditional on
      a direct-mode build.
- [ ] Q2 `FatSecretClient` takes its base URL from `BuildConfig.LIGHTFARE_API_URL` and calls `/v1/search`,
      `/v1/food/{id}`, `/v1/barcode/{code}` with no token work of its own when in proxy mode.
- [ ] Q3 The proxy's error bodies map onto the existing `RemoteFailure` notices (`rate_limited`,
      `unknown_barcode`, `not_configured`), so no screen changes.
- [ ] Q4 Gates: `:tool:testDebugUnitTest`, `:tool:assembleDebug`, `:tool:lightSdkValidateDependencies`, and
      the secret scan over the release APK showing no credential values.
