# Tasks — ui-round-5

## Card L — the fixed five-slot footer

- [ ] L1 `footerSlots` returns the same five slots on every panel, left to right: home, diary, quick
      add, fasting, settings; `Panel.LIBRARY` stays for the add flow; `FooterSlot` carries
      `HOME`, `DIARY`, `QUICK_ADD`, `FASTING`, `SETTINGS`, plus the item view's `TRASH` and `CHECK`.
- [ ] L2 Glyphs: home (`ACCEPT`), diary (`LIST`), quick add (`ADD`), fasting (`ALARM`), settings
      (`SETTINGS`); no locally drawn navigation mark. `CONTROL_GLYPH_UNITS` stays 1.5 and
      `FOOTER_HEIGHT_UNITS` stays 3.
- [ ] L3 Slot taps open the destination at root level: history cleared, panel swapped, no stacking.
- [ ] L4 Unit tests for the five-slot map on every panel, and for home clearing history.

## Card M — back at the top left, item view dynamic

- [ ] M1 A shared top-bar component: back at the left, title centred, nothing at the right. Used by diary,
      fasting, quick add, library, settings, water, weight, height.
- [ ] M2 Back pops one level and is described `Back`; home draws no back.
- [ ] M3 `ENTRY_EDIT` footer is `TRASH` + `ACCEPT` (check in a circle) only; the centre is empty; the panel
      keeps no delete or save row of its own.
- [ ] M4 Trash arms then deletes; back on this view cancels without writing.
- [ ] M5 Tests: item-view slots, arming, cancel-writes-nothing.

## Card N — library panel and the diary's new door

- [ ] N1 The library panel is the existing food search surface: saved foods, bundled catalogue, Fat Secret,
      barcode; search focused on open.
- [ ] N2 Quick add is unchanged: four meals, weight row, clock preselection, no explanation copy.
- [ ] N3 The day-and-energy block on home opens today's diary; the block keeps its current drawing.
- [ ] N4 Fasting page's footer is the five slots; its old back/plus slots are gone.

## Card U — home's top bar is title-only

- [ ] U1 Home's top bar is `LIGHTFARE` and nothing else: no back at the left, no settings control at the
      right. Settings opens from the footer's fifth slot.
- [ ] U2 Audit every panel's top bar for a control the footer already carries; none may repeat one.
- [ ] U3 Home's bar stays three grid units tall, so the first content row keeps its y.

## Gates

```bash
export PATH="/usr/sbin:/usr/bin:$PATH"
export ANDROID_HOME=$HOME/.local/share/light-tern-toolchain/android-sdk
export JAVA_HOME=$HOME/.local/opt/temurin21
./gradlew :tool:testDebugUnitTest :tool:assembleDebug
npx -y @fission-ai/openspec@latest validate ui-round-5 --strict
```

## Verification on device

- Screenshot of every panel showing the same five glyphs.
- Measured footer height and glyph size, matching the pre-change values.
- Item view: trash/check present, back cancels, second trash press deletes.
