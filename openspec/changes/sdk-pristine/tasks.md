# Tasks: sdk-pristine

## 1. The SDK is upstream again

- [x] 1.1 Restore `sdk/ui/src/main/kotlin/com/thelightphone/sdk/ui/LightScrollView.kt` and
      `sdk/ui/src/test/kotlin/com/thelightphone/sdk/ui/LightScrollViewLayoutTest.kt` from
      `upstream-v0.4.2`; `LightScrollBarPosition` has only `Outside` and `Inside` again.
- [x] 1.2 Commit the revert so `git diff --stat upstream-v0.4.2..HEAD -- sdk/` prints nothing.

## 2. The tool owns its scroll container

- [x] 2.1 Add `tool/src/main/kotlin/dev/loosewire/lightfare/ui/FareScroll.kt`: a `Column` with
      `fillMaxSize` and `verticalScroll`, no bar and no reserved gutter.
- [x] 2.2 Replace all twelve `LightScrollView(…, scrollBarPosition = LightScrollBarPosition.None)`
      call sites with `FareScroll(…)`, carrying `modifier` (and any `scrollState`) unchanged.
- [x] 2.3 Drop the `LightScrollBarPosition` and unused `LightScrollView` imports; no
      `LightScrollBarPosition.None` remains under `tool/`.

## 3. Make the bug impossible to repeat

- [x] 3.1 Add executable `scripts/check-sdk-pristine.sh`, diffing `sdk/ plugin/ lint-rules/ builder/`
      against `upstream-v0.4.2` and explaining how to fetch the tag when it is missing.
- [x] 3.2 Add the script and the builder's release command to the gates in `AGENTS.md`, with a
      read-only rule for the four upstream trees.

## 4. Version and record

- [x] 4.1 `tool/lighttool.toml` → `versionName = "0.2.2"`, `versionCode = 4`.
- [x] 4.2 This change, validated `--strict`.

## 5. Verification

- [x] 5.1 `bash scripts/check-sdk-pristine.sh`; `git diff --stat upstream-v0.4.2..HEAD -- sdk/`
      empty; `git grep -n "LightScrollBarPosition.None" -- tool/` empty.
- [x] 5.2 `./gradlew :tool:testDebugUnitTest`.
- [x] 5.3 `./gradlew :tool:lightSdkValidateDependencies`.
- [x] 5.4 Their command is green:
      `./gradlew :tool:assembleRelease --no-build-cache -DlightSdk.unsigned=true -DlightSdk.toolOnly=true -DlightSdk.abiFilters=arm64-v8a`.
- [x] 5.5 `./gradlew :tool:assembleDebug`.
- [x] 5.6 `npx -y @fission-ai/openspec@latest validate sdk-pristine --strict`.
