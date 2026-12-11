# sdk-pristine

## Why

The 0.2.1 submission failed on Light's build server in `:tool:compileReleaseKotlin` with twelve
`Unresolved reference 'None'` errors. Every one was `LightScrollBarPosition.None`, an enum value the
tool used but upstream `v0.4.2` does not have.

It compiled locally because commit `213a9d4` had added `None` to `sdk/ui/LightScrollView.kt` in this
repository, and the local `settings.gradle.kts` puts that SDK on the tool's classpath. Their server
does not: it stages only `tool/` and compiles it against its **own baked-in copy** of the SDK. So a
local patch to `sdk/` (or `plugin/`, `lint-rules/`, `builder/`) is invisible to the gate that
matters, and every local gate stays green while the submission fails.

The fix is packaging, not product: revert the SDK to upstream, give the tool the container it needs
in tool code, and make the release check run their command so this class of mistake cannot pass
again. No screen, colour, spacing, type or behaviour changes.

## What changes

- **`sdk/` returns to upstream `v0.4.2`.** `LightScrollBarPosition.None` and its test are removed;
  `git diff upstream-v0.4.2..HEAD -- sdk/` is empty.
- **The tool owns the container.** `tool/src/main/kotlin/dev/loosewire/lightfare/ui/FareScroll.kt`
  is a `Column` with `verticalScroll` and no bar or gutter — exactly what `None` did in the SDK.
  The twelve call sites (AddScreen ×2, CopyScreen, DiaryScreen, EntryEditScreen, FastScreen,
  HeightEditorScreen, HomeScreen, SettingsScreen ×2, WaterCustomScreen, WeightEntryScreen) use it
  with the same `modifier` and `scrollState` semantics, and the `LightScrollBarPosition` imports go.
- **A guard, in the gates.** `scripts/check-sdk-pristine.sh` fails when any of the four upstream trees
  differs from `upstream-v0.4.2`, and `AGENTS.md` gains both that check and their exact release
  command — `:tool:assembleRelease` with `toolOnly`, `unsigned` and `arm64-v8a`.
- **The version moves to 0.2.2 (code 4).** The `v0.2.1` tag is immutable and points at a tree their
  builder cannot compile, so the next submission needs a new tag.

## Impact

- Capability `submission-build` (new).
- `sdk/ui` (reverted), `tool/.../ui/FareScroll.kt` (new), ten screens (container swap only),
  `scripts/check-sdk-pristine.sh` (new), `AGENTS.md`, `tool/lighttool.toml`.
- No schema change, no network change, no new dependency.
