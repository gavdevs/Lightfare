# AGENTS.md — Lightfare

A nutrition diary for the Light Phone III, built as an official Light SDK tool
(`dev.loosewire.lightfare`, label **Lightfare**). Bazel-free, single Gradle repo forked from
`lightphone/light-sdk` v0.4.2: the SDK modules (`sdk/`, `plugin/`, `lint-rules/`, `builder/`) are
untouched upstream code; all product code lives in `tool/`.

Owner decision (2026-12-08): this ships first as a personal build the owner installs and tests.
Tool Library submission comes later. It may later be folded into HealthForge, so the domain layer
stays free of Android imports.

## Non-negotiables

- **Network only for food lookup (owner decision 2026-12-10).** The single permitted network path is
  Fat Secret: search, food detail and barcode, over `INTERNET`, using credentials injected at build
  time from a file outside the repo. Every fetched food is cached locally before it can be logged, so
  the app never needs the network to *read* a diary. No accounts, no analytics, no telemetry, no other
  host. Every failure (offline, rejected key, unauthorised network) degrades to the bundled catalogue
  with a visible, specific notice — never a dead screen, never a silent empty result. A build without
  credentials ships bundled-only. This rule supersedes the earlier "no network in v1".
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
- Database: `SealedLightContext.buildDatabase(Db::class.java, "lightfare.db") { … }` — the `configure`
  hook takes `createFromAsset("foods.db")` for the read-only seed and `addMigrations` later.
- `LightActivity.onPause` does not dispose composition: gate refresh work on `onScreenShow` /
  `onAppPause` and never start background work from a composable.
- Do not bump `versionCode` in `tool/lighttool.toml` without the owner; do not add capabilities.

## Data

- Seed: USDA FoodData Central **SR Legacy** (public domain, CC0), converted by
  `tools/build-foods-db/` into `tool/src/main/assets/foods.db`. The converter is a dev tool (Python 3
  stdlib only), never shipped. The built DB and the script are both committed.
- 18 nutrients: energy, protein, fat, saturated fat, carbohydrate, fibre, sugars, net carbs
  (derived), sodium, potassium, calcium, iron, magnesium, zinc, vitamin A, vitamin C, vitamin D,
  vitamin B12, folate.
- User data: separate Room database (`lightfare.db`) — entries, meals, custom foods, barcodes,
  water, fasts, settings, targets. Export/import is versioned JSON.

## Gates

```bash
export PATH="/usr/sbin:/usr/bin:$PATH"
export ANDROID_HOME=$HOME/.local/share/light-tern-toolchain/android-sdk
export JAVA_HOME=$HOME/.local/opt/temurin21
./gradlew :tool:testDebugUnitTest      # JVM domain tests
./gradlew :tool:assembleDebug          # APK
./gradlew :tool:lightSdkValidateDependencies
npx -y @fission-ai/openspec@latest validate add-lightfare-mvp --strict
```

The SDK is in-tree and included by `settings.gradle.kts` directly — there is no `lightSdk.path`
property to pass (that pattern belongs to the separate-checkout repos). See `docs/BUILD.md`.
