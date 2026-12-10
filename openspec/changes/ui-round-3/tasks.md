# Tasks

## Card A — chrome, water, add-food (files: HomeScreen.kt, Footer.kt, DiaryScreen.kt, AddScreen.kt, Common.kt, WaterCustomScreen.kt)

- [ ] A1 Top bar: inset the bar's contents on all four sides and add a gap between the bar and the content below, on home and on every panel that draws one. The gear and title must not touch the frame.
- [ ] A2 Diary: stop reserving the top bar when a panel has neither title nor action. The day bar becomes the first row; delete the empty band above it.
- [ ] A3 Footer left slot: at root show `LightIcons.ALARM` described as the fasting page and open the fasting page; above root keep `LightIcons.BACK` popping history. No `onBackPressed` override.
- [ ] A4 Water container derivation: preset container is 250 mL in metric and 236.6 mL (8 fl oz) in imperial; changing unit system re-derives a preset container and keeps a custom one.
- [ ] A5 Water rendering: a preset metric container prints `250 ML`, an imperial one prints `8 FL OZ`; never print a metric preset as `8.5 fl oz`. A custom container prints its value in the unit system in force with the other system in parentheses.
- [ ] A6 Water interaction: tapping vessel N saves N containers immediately; a visible custom-amount control sits on the section (no hold gesture, no hidden wheel). Remove the `HOLD` affordance.
- [ ] A7 Add-food: delete the `SUGGESTED` tag and `PRESELECTED FROM THE CLOCK` copy; keep the clock-based pre-selection.
- [ ] A8 Unit tests for A4 (both presets, custom preserved across a switch) and for the container caption text in both systems.

## Card C — one spacing rhythm (files: DiaryScreen.kt, DiaryAccordion.kt, Common.kt)

- [ ] C1 Name the two spacing constants once, where every panel can reach them: `ROW_GAP` (one grid unit) and `SECTION_GAP` (two grid units). Panels consume the constants; no panel keeps a private spacing literal.
- [ ] C2 Diary meal rows use `ROW_GAP` between them, not a larger bespoke gap.
- [ ] C3 The boundary above and below the meal group carries `SECTION_GAP`, so the group reads as a section rather than four loose bands.
- [ ] C4 Expanded meal entries use `ROW_GAP`; a meal row keeps identical padding whether collapsed or expanded.
- [ ] C5 Report measured pixel gaps in the verdict: between two meal rows before and after, and the same gap on the home panel, proving they match.

## Card B — fasting page (files: FastScreen.kt, new FastingPage.kt, HomeScreen.kt, domain/HomeSection.kt, domain/Fasting.kt, data DAO if a history query is needed)

- [ ] B1 Remove fasting from home: no section, no caption, no inline control. `HomeSection` loses `FASTING`; ordering tests updated.
- [ ] B2 Fasting page: timer at `Heading`, window line, start/end action, alarm control; window editable on the page.
- [ ] B3 History graph: recent days' fast length against the target, visual only. Meeting the target must read differently from falling short; a day with no recorded fast is absent, not zero.
- [ ] B4 Graph needs data: query recent fasts (start/end per day) from the existing fasts table; no schema change beyond indexes if required.
- [ ] B5 Page reachable from the footer alarm at root; back returns to home.
- [ ] B6 Tests: history bucketing (target met / short / absent) and page navigation.

## Gates (each card)

- [ ] `./gradlew :tool:testDebugUnitTest`
- [ ] `./gradlew :tool:assembleDebug`
- [ ] `./gradlew :tool:lightSdkValidateDependencies`
- [ ] `npx -y @fission-ai/openspec@latest validate ui-round-3 --strict`
