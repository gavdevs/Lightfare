# Tasks — log-any-day

Base: `factory/sync-history` @ `6307085`. The day bar and the diary's date plumbing are that change's;
do not re-implement or revert them.

## 1. One weight write path

- [x] `SettingsScreen`: the `WEIGHT` row opens `WeightEntryScreen` for today instead of editing the
      value inline; the inline body-weight editor is removed and the goal-weight editor stays
- [x] `logWeight` remains the only writer of `settings.weight_kg` (targets follow the latest weigh-in)
- [x] settings tests that assert the removed editor are deleted, not left failing
- [x] the settings screen still reads back the stored value after a save, with one line of truth

## 2. Weigh-ins in the queue

- [x] a stored weigh-in with no mark is selected for push on `weight:<date>`, bounded by the batch limit
- [x] the selection rule is a pure function in `domain/`, covered by a JVM test (rows + marks in, dates
      out), so it is testable without Room
- [x] `pendingCount()` counts unmarked weigh-ins, so the status line cannot report zero while one waits
- [x] a weight mark whose row is gone is dropped instead of being retried forever
- [x] `SyncStatusLine`: the queued line reads `N PENDING` (not `N ENTRIES PENDING`); test updated
- [x] `device.push` body is unchanged: `{ date, kg, clientUpdatedAt }` per date (already covered in
      `SyncJsonTest`; do not change the wire)

## 3. Past days are loggable

- [x] `DiaryAccordion.addAllowed(date, today)` allows every date at or before today; a future date is
      still refused
- [x] the diary's floating plus opens the add flow for the day on screen, not for today
      (`QuickAddButton.quickAdd` gains the date; other panels keep today)
- [x] `AddScreen`'s weigh-in row writes the screen's own `date`, not `DayKey.today()`
- [x] the add panel's top bar carries the date when it is not today, and reads as it does now on today
- [x] `COPY FROM YESTERDAY` stays anchored to the viewed date (`DayKey.shift(date, -1)`)
- [x] tests: `addAllowed` past/today/future; a status-line and menu-label test

## 4. Labels and docs

- [x] `MenuScreen`: `LOG FOOD` → `LOG`; `MenuRowsTest` updated
- [x] `openspec/changes/nav-menu/specs/navigation/spec.md` label line updated to `LOG` so the repo does
      not carry two contradictory labels
- [x] `docs/tool-library.md` claim table updated if it names the old label

## 5. Gates

```bash
export PATH="/usr/sbin:/usr/bin:$PATH"
export ANDROID_HOME=$HOME/.local/share/light-tern-toolchain/android-sdk
export JAVA_HOME=$HOME/.local/opt/temurin21
bash scripts/check-sdk-pristine.sh
./gradlew :tool:testDebugUnitTest :tool:lightSdkValidateDependencies
./gradlew :tool:assembleRelease --no-build-cache -DlightSdk.unsigned=true \
  -DlightSdk.toolOnly=true -DlightSdk.abiFilters=arm64-v8a
npx -y @fission-ai/openspec@latest validate log-any-day --strict
```

## 6. Verification (card worker, not the implementer)

- [ ] on the device: DIARY → `‹` to a past day → the meal rows draw `+` → add food → the row lands on
      that date and that day's totals move, today's do not
- [ ] on the device: a past day's `WEIGH IN` stores that date; today's weigh-in is untouched
- [ ] after the next attempt: HealthForge `weight_entries` holds a row for that date with
      `client_updated_at` set (today all three rows carry NULL, which is the defect)
- [ ] the menu reads `LOG`; a screenshot and `uiautomator` dump of the past-day add flow's top bar
- [ ] report in the verdict, not in a spec file: the pinned acceptance files are frozen

## 7. A past day's chooser (owner decision, 2026-12-13)

- [x] the diary's floating plus on a date before today opens the chooser (`ADD TO · <day>`), not a meal
- [x] the meal the clock is in still opens on today, from the diary and from every other panel
- [x] the rule is pure and JVM-tested (date, today, clock-meal in; meal or null out)
- [x] the `WEIGH IN` row is reachable on a past day and writes that date
