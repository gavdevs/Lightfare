# AGENTS.md — Lightfare

A nutrition diary for the Light Phone III, built as an official Light SDK tool
(`dev.loosewire.lightfare`, label **Lightfare**). Bazel-free, single Gradle repo forked from
`lightphone/light-sdk` v0.4.2: the SDK modules (`sdk/`, `plugin/`, `lint-rules/`, `builder/`) are
untouched upstream code; all product code lives in `tool/`.

Owner decision (2026-12-08): this ships first as a personal build the owner installs and tests.
Tool Library submission comes later. It may later be folded into HealthForge, so the domain layer
stays free of Android imports.

## Non-negotiables

- **Network only where the owner turns it on (owner decisions 2026-12-10, 2026-12-11).** There are
  exactly two permitted network paths, both off on a fresh install, each behind its own disclosure.
  Nothing else may leave the phone: no accounts, no analytics, no telemetry, no third host.
  1. **Fat Secret food lookup.** Search, food detail and barcode, over `INTERNET`. Turning
     `FAT SECRET SEARCH` on requires a disclosure naming exactly what leaves the phone (search words,
     a barcode, a food id) and what never does (meals, weight, fasts, water, history). Fat Secret's
     token is minted server-side, so the app calls the open-source proxy in `api/`
     (`https://lightfare.loosewire.dev`) and the APK carries **no** client id or secret — never put
     one back in the build. Every fetched food is cached locally before it can be logged, so the app
     never needs the network to *read* a diary. Every failure (offline, rate limit, rejected key,
     unauthorised network) degrades to the bundled catalogue with a visible, specific notice — never
     a dead screen, never a silent empty result.
  2. **A self-hosted diary server the owner names.** Off until the owner types an origin and passes
     the disclosure in Settings; the disclosure names what leaves (food entries with grams and
     nutrients, water totals, weigh-ins) and what never does (the food catalogue, Fat Secret cache
     rows, fasts, meal skips, custom foods). The server list is one origin, never a directory of
     hosts. The contract is `docs/sync-protocol.md`; self-hosting is `docs/self-hosting.md`. Sync
     never gates a local write: the local database stays the truth, the server is a copy, and a
     missing server is one line in Settings and nothing else.

  This rule supersedes the earlier "no network in v1", and the Fat Secret paragraph supersedes the
  earlier "the single permitted network path".
- **Canonical units in storage.** Grams and millilitres only. Every display unit (oz, lb, fl oz,
  cup, serving) is a conversion at render time through `domain/Units.kt`. No stored value is ever
  imperial.
- **Missing is null, never zero.** A food that does not report vitamin D stores `null`; the UI says
  unknown. Zero is reserved for a measured zero.
- **Deterministic maths.** Targets, conversions, macro splits, fasting windows and net carbs are pure
  functions in `domain/`, covered by JVM unit tests. No `Float`, no locale-dependent formatting in
  the maths; rounding happens once, at display.
- **Square corners, minimal chrome.** Black field, white/grey type, hairlines, wheel-first lists. No
  Material3 components, no cards, no rounded corners. Icons are permitted — and preferred — for
  navigation and section anchors where a glyph reads faster than a word (owner decision 2026-12-10);
  body copy and row labels stay textual.
- **Choose from a set with the picker; type amounts.** Choosing one value from a fixed set goes
  through the shared full-page picker (`ui/PickerScreen.kt`) — never a control that cycles on repeated
  taps. An amount is entered by typing it through the SDK text entry, with `−`/`+` as the alternate.

## SDK constraints that shape the code (verified against v0.4.2)

- Blocked imports: `android.app.*`, `android.content.Context`, `android.content.Intent`,
  `androidx.activity.*`, `androidx.appcompat.*`, `java.lang.reflect.*`, `kotlin.reflect.*`.
- Blocked calls: `getSystemService(`, `startActivity(`, `startService(`, `bindService(`,
  `registerReceiver(`, `contentResolver`, and every `LocalContext` / `LocalView` /
  `LocalLifecycleOwner`.
- Allowed permissions only: `INTERNET`, `ACCESS_NETWORK_STATE`, `CAMERA`, `VIBRATE`, `WAKE_LOCK`,
  `POST_NOTIFICATIONS`, `RECORD_AUDIO`, `READ_MEDIA_AUDIO`, locations, `NFC`. No storage permission —
  file work goes through the SDK (`LightFileShare`, `LightContentPicker`).
- Permitted dependencies are a closed list. Use what is there: `androidx.room` (+ KSP),
  `kotlinx-serialization`, `kotlinx-datetime`, `androidx.datastore`, `com.google.zxing:core`,
  `org.jetbrains.kotlinx:kotlinx-coroutines`. Declare nothing else. Exact versions only.
- Database: `SealedLightContext.buildDatabase(Db::class.java, "lightfare.db") { … }` for user data. The
  shipped catalogue is a second, read-only-in-practice Room database opened from an assembled file:
  `CatalogueAssets.ensureInstalled(context)` writes the parts into `filesDir/foods/foods.db` once,
  hash-checked against `parts.json`, and `Databases.foods` passes it to `createFromFile(…)`. Do not
  reintroduce `createFromAsset` — see the asset policy below.
- `LightActivity.onPause` does not dispose composition: gate refresh work on `onScreenShow` /
  `onAppPause` and never start background work from a composable.
- Do not bump `versionCode` in `tool/lighttool.toml` without the owner; do not add capabilities.

## Data

- Seed: USDA FoodData Central **SR Legacy** (public domain, CC0), downloaded and converted by
  `tools/build-foods-db/` (Python 3 stdlib only, never shipped). The script emits
  `tool/src/main/assets/foods/foods.part01.dat`, `part02.dat` … plus `parts.json` (whole-file byte
  count and SHA-256). The parts and the script are both committed; the intermediate `.db` is not.
- **Light's build server sets the asset policy, so treat `builder/lightbuilder/` as the contract.**
  Assets may only use the extensions in `allowlist.py` (images, audio, fonts, `json txt md csv html css
  bin dat`) — **no `.db`** — and `extract.py` refuses any file over 5 MiB (100 MiB total). That is why
  the catalogue ships split: 9,039,872 bytes failed both rules. Before any submission, prove the tree
  passes by running their own extractor over it, not by a host `assembleDebug`.
- Assembly at runtime: `CatalogueAssets.ensureInstalled` reuses an existing file only when its length
  and SHA-256 match `parts.json`, otherwise it rebuilds into `foods.db.partial` and renames on success —
  a partial file must never reach Room.
- 18 nutrients: energy, protein, fat, saturated fat, carbohydrate, fibre, sugars, net carbs
  (derived), sodium, potassium, calcium, iron, magnesium, zinc, vitamin A, vitamin C, vitamin D,
  vitamin B12, folate.
- User data: separate Room database (`lightfare.db`) — entries, meals, custom foods, barcodes,
  water, fasts, settings, targets. Export/import is versioned JSON.

## The upstream trees are read-only

**Never modify `sdk/`, `plugin/`, `lint-rules/` or `builder/`.** Light's build server stages only
`tool/` and compiles it against its **own baked-in copy** of those four trees, so a patch here compiles
locally and fails on their server (0.2.1 failed exactly this way: `LightScrollBarPosition.None` added
to `sdk/ui/`, unresolved in their `compileReleaseKotlin`). They must stay byte-identical to upstream
`v0.4.2`; `scripts/check-sdk-pristine.sh` proves it. Anything the tool needs from the SDK belongs in
`tool/` — the tool's own scroll container is `ui/FareScroll.kt`, not a new SDK enum value.

Locally the SDK is in-tree and included by `settings.gradle.kts` directly — there is no `lightSdk.path`
property to pass (that pattern belongs to the separate-checkout repos) — so a local build cannot catch
this class of mistake. Only the release check below can. See `docs/BUILD.md`.

## Gates

```bash
export PATH="/usr/sbin:/usr/bin:$PATH"
export ANDROID_HOME=$HOME/.local/share/light-tern-toolchain/android-sdk
export JAVA_HOME=$HOME/.local/opt/temurin21
bash scripts/check-sdk-pristine.sh     # sdk/ plugin/ lint-rules/ builder/ == upstream v0.4.2
./gradlew :tool:testDebugUnitTest      # JVM domain tests
./gradlew :tool:assembleDebug          # APK
./gradlew :tool:lightSdkValidateDependencies
npx -y @fission-ai/openspec@latest validate --all --strict
```

The release check is their command, with their four flags — run it before every submission:

```bash
./gradlew :tool:assembleRelease --no-build-cache -DlightSdk.unsigned=true \
  -DlightSdk.toolOnly=true -DlightSdk.abiFilters=arm64-v8a
```

## Tool Library submissions

- Their dashboard reads the **default branch** (`main`) to register the package name, so `main` must
  always contain the tool and not only the specs.
- **The fork carries Light's own tags, in the same namespace as ours** (`v0.0.3` … `v0.4.2`,
  `v0.3.0` = their SDK release). Before tagging a Lightfare release, run `git tag -l 'v<ver>'`: if the
  name already points outside our history, move it first with
  `git tag upstream-sdk-<ver> <old> && git tag -d <ver>`, then tag ours. A plain `git tag` fails with
  "already exists" *and* a following `git push origin <tag>` publishes the wrong commit — that happened
  once with `v0.3.0` and needed a force push to correct. Verify with
  `git merge-base --is-ancestor <tag> main`.
- The build is produced from the **git ref you submit** — use an immutable tag, not a branch. Their
  server stages `tool/src/main/{kotlin,java,res,assets}`, `tool/build.gradle.kts` and
  `tool/lighttool.toml`, builds and signs it in an isolated container, and hands back a signed APK.
  Anything outside those trees is invisible to their build, so nothing the app needs at runtime may
  live elsewhere.
- `versionCode` in `tool/lighttool.toml` must exceed the last version listed. `0.2.0 / 2` was rejected
  before gradle by the asset policy; `0.2.1` failed to compile against their unpatched SDK. `0.2.2 / 4`
  is the first build to survive their server: submitted as ref `v0.2.2` and built signed on 2026-12-11.
  Its tag is immutable — the next submission is a new `versionCode`, never a re-push of `v0.2.2`. `0.3.0 / 5` is the interaction round (pickers, typed amounts, every
  portion, the fasting switch). `0.4.0 / 6` is the one-place round: adding and editing a food are one
  panel, the five-door footer becomes an ellipsis menu with a floating quick add, every screen sits on
  one scaffold, the amount band is the app's only stepper, screens name type roles, and a diary can be
  synced to a server the owner hosts.
- The listing text lives in `docs/listing-description.md` (1,000-character limit, markdown accepted)
  and `docs/version-0.3.0.md`; screenshots in `docs/screenshots/`. Keep `docs/tool-library.md`'s claim
  table true — it maps each listing claim to the file that proves it.

## BrightMarket (the catalogue on the phone)

- Listed: `dev.loosewire.lightfare`, category `health`, from submission issue
  [gi-os/brightmarket-index#185](https://github.com/gi-os/brightmarket-index/issues/185) and its PR
  #186. The index is rebuilt hourly from GitHub — nothing is re-submitted per release.
- It reads the **newest non-prerelease release** (one unambiguous `.apk`, versionCode out of the
  manifest), `docs/screenshots/*` sorted by filename, `docs/icon.png`, and the repo's name and
  description. Full contract, and what must not drift, in `docs/brightmarket.md`.
- The catalogue pins the APK's signing certificate (`CN=LightSDK Dev`,
  SHA-256 `b9c33e29…5f28`). A release signed with a different key is not offered as an update; a
  certificate change needs a handover entry in their `scripts/build_index.py` first.
