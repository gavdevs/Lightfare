# Tasks: Fat Secret search

## 1. Client

- [ ] 1.1 `FatSecretClient`: client-credentials token with Basic auth, cached until 5 min before
      expiry, one re-mint on 401.
- [ ] 1.2 `search(expression)` against `/rest/foods/search/v3`.
- [ ] 1.3 `food(id)` detail with servings; barcode lookup behind the premier scope with a
      distinct "key cannot scan" state.
- [ ] 1.4 Timeouts 5 s/8 s; no retry storms.

## 2. Mapping

- [ ] 2.1 Serving list with grams preferred; name-only servings fall back to gram entry.
- [ ] 2.2 All 18 nutrients mapped; absent → null; net carbs derived locally.
- [ ] 2.3 Payload parsing tolerates both `foods_search` and `foods` shapes.

## 3. Storage and offline

- [ ] 3.1 `remote_foods` table (food id, name, brand, per-100 g nutrients, servings) + migration.
- [ ] 3.2 Entries referencing a cached food render offline; cache upserts on re-fetch.

## 4. UI

- [ ] 4.1 Add screen searches remote first, falls back to bundled, shows the state line.
- [ ] 4.2 Per-row credit: Fat Secret vs bundled.
- [ ] 4.3 Failure matrix strings: offline, sign-in failed, unavailable network, no matches.

## 5. Credentials

- [ ] 5.1 Gradle reads `~/.config/lightfare/fatsecret.env`; `.gitignore` covers local config.
- [ ] 5.2 Missing file fails the build with a clear message (allow an explicit
      `-PallowNoFatSecret=true` for offline/CI builds).

## 6. Verification

- [ ] 6.1 Unit tests: token cache/refresh, serving maths, mapping with gaps, failure matrix.
- [ ] 6.2 Gates: `:tool:testDebugUnitTest`, `:tool:assembleDebug`,
      `:tool:lightSdkValidateDependencies`, `openspec validate --strict`.
- [ ] 6.3 Device: search "peanut butter" over the owner's network, log a result, reopen it with
      Wi-Fi off.
