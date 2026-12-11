# nav-menu — tasks

Owner decisions, 2026-12-11: no bottom navigation bar; nav behind a three-dot menu that reads like
the LightOS home list; quick add kept, floating on the centre line; no wheel or key actions (the
separate `no-key-actions` change).

## 1. Chrome: one bar, one corner

- [x] 1.1 `ui/Footer.kt` keeps `Panel`, `PanelHistory`, `PanelDoor`, the two door helpers and
      `openPanel`; `NAVIGATION_SLOTS`, `FooterSlot`'s navigation members, `footerSlots`,
      `footerTarget`, `footerIcon` and the nav half of `Footer` are deleted. The logged item's
      trash/check row moves to a small `EntryActions` composable in the same file.
- [x] 1.2 `Panel` gains `MENU`; `openPanel` gains the `MENU` case, opening it rooted.
- [x] 1.3 `ui/Common.kt`'s `PanelTopBar` takes an `onMenu` and passes
      `LightBarButton.LightIcon(LightIcons.ELLIPSES, contentDescription = "Menu", sizeUnits =
      CONTROL_GLYPH_UNITS)` as `rightButton`. Home's inline `LightTopBar` gets the same button.
- [x] 1.4 Every other call site of `Footer(panel = …, onOpen = …)` is deleted: home, diary,
      settings, fast, copy, add, water, weight, height.

## 2. The menu panel

- [x] 2.1 `ui/MenuScreen.kt`: `PanelTopBar("MENU", onBack)` and six rows — `TODAY` (`ACCEPT`),
      `DIARY` (`LIST`), `LOG FOOD` (the local circled plus glyph), `FASTING` (`ALARM`), `SEARCH
      FOODS` (`SEARCH`), `SETTINGS` (`SETTINGS`).
- [x] 2.2 A row is 3 grid units tall, inset by `PANEL_INSET_UNITS`, one hairline under each, glyph
      in the 1.5-unit column then the word; the row matching the opening panel reads `lighten =
      true` and does nothing when pressed.
- [x] 2.3 A row opens through `openPanel` with `PanelHistory.ROOT.rooted(panel)`, so back lands on
      the menu.

## 3. The floating plus

- [x] 3.1 `Glyph.PLUS_IN_CIRCLE` in `ui/Glyphs.kt`, drawn in the same one-unit stroke and radius as
      `drawCheckCircle`, and drawn through the existing `GlyphIcon` rather than a second painter
      helper.
- [x] 3.2 `ui/QuickAddButton.kt` (or `Common.kt`): a `Box` aligned `BottomCenter` in the panel's
      root column — 3-unit touch square, 1.5-unit glyph, `lightClickable`, content description
      `Add food`. Nothing is drawn behind it: no fill, no ring but the glyph's own.
- [x] 3.3 Each panel carrying it adds 2 units of bottom padding to its scroll content (replacing
      the 1-unit trailing spacer), so the reserve is the control's alone.
- [x] 3.4 The plus opens the same add flow the footer's centre slot opened, with the meal picker
      preselected by `Meals.forClock()`; saving returns to the panel it was opened from.

## 4. Contract tests

- [x] 4.1 `footerSlots` / `footerTarget` / `footerIcon` tests are replaced by `menuRows(opening:
      Panel)` tests: the six rows in order, their glyphs, exactly one marked row, and that no row
      targets `MENU` itself.
- [x] 4.2 A test asserts no `Footer(` navigation call survives in `tool/src/main/kotlin` (the
      panel's own action rows excepted).

## Gates

```bash
export PATH="/usr/sbin:/usr/bin:$PATH"
export ANDROID_HOME=$HOME/.local/share/light-tern-toolchain/android-sdk
export JAVA_HOME=$HOME/.local/opt/temurin21
bash scripts/check-sdk-pristine.sh
./gradlew :tool:testDebugUnitTest :tool:lightSdkValidateDependencies
npx -y @fission-ai/openspec@latest validate nav-menu --strict
./gradlew :tool:assembleRelease --no-build-cache -DlightSdk.unsigned=true \
  -DlightSdk.toolOnly=true -DlightSdk.abiFilters=arm64-v8a
```