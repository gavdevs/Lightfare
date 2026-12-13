# log-any-day

Status: **draft** — owner request, 2026-12-13. Base: `factory/sync-history` @ `6307085` (the day bar
this change threads a date through is that change's work; merge that one first).

## Why

Owner, 2026-12-13: *"I've been logging my weight through Lightfare, and that weight does not end up on
the HealthForge database … I also want the ability to go back in the diary page and edit previous days.
I want to be able to add food and edit food on previous days, not just today, and then I also want to
change the navigation item from log food to just log because we're also logging weight."*

Three findings behind that request, all checked against the running server and this tree.

**1. No weigh-in written by the phone has ever reached the server.** HealthForge's `weight_entries`
holds three rows — 2026-11-30, 2026-12-06, 2026-12-13 — and every one carries
`client_updated_at = NULL`, which is the web's write path. Device writes do land: `diary_entries` has
42 rows with `source = 'device'`, and two `water_entries` rows carry a phone change time. So the sync
transport works and the weigh-in is the one row that never queues.

**2. Two holes in the client explain it.** The Settings `WEIGHT` row edits `settings.weight_kg` and
nothing else — no `weights` row, no sync mark, no pushable write. And the queue backfills rows with no
mark for *food entries only* (`unmarkedEntries`), so a weigh-in stored before sync was switched on is
never sent even though the weigh-in screen does mark the ones written after it.

**3. The diary can only be viewed in the past, not corrected.** `DiaryAccordion.addAllowed(date,
today)` returns `date == today`, so a past day draws no plus; the add flow always logs to today
(`quickAdd()` passes `DayKey.today()`), and every weigh-in is written for today
(`WeightEntryScreen(it, DayKey.today(), …)`) regardless of the day on screen. Editing an existing row
is already allowed on any date — adding is not.

## What changes

- **One weight write path.** Settings' `WEIGHT` row opens the weigh-in screen for today instead of
  editing the body weight inline. Every weigh-in therefore writes a `weights` row and queues
  `weight:<date>`, and the stored body weight the targets use stays the latest weigh-in (it already
  follows a save).
- **The queue carries weigh-ins, including old ones.** A stored weigh-in with no mark is pushed on the
  next attempt on its `weight:<date>` ref, bounded by the same batch limit as everything else.
- **Every day the diary can show can be logged.** The meal row's `+` is drawn for any open date up to
  today, so food is added to the day on screen, not to today.
- **A weigh-in belongs to the day it is logged for.** The `WEIGH IN` row in the add flow writes the
  date being viewed, and the diary day shows that date's value.
- **The add flow names its day.** The floating plus on a past diary day opens that date's flow, and
  the add panel's top bar carries the date whenever it is not today, so nothing is silently written to
  the wrong day.
- **The menu row reads `LOG`.** Label only: same position, same glyph, same destination.
- **The status line counts weigh-ins.** `N PENDING` rather than `N ENTRIES PENDING`, because a weigh-in
  that has not left is what the owner was actually looking at.

## Out of scope

- Any server change. `device.push` already upserts weigh-ins by `(profile, date)` and reports stale
  writes; `device.days` already returns `weightKg`.
- Water and meal skips for past days beyond what already works (`skippedMeals` is per date), fasts,
  custom foods.
- Automatic background sync, and a sync attempt from the diary or the weigh-in screen: the attempt
  stays where it is today, on Home and Settings opening.
- The Add panel's `COPY FROM YESTERDAY` rule, other than keeping it anchored to the viewed date.

## Worked example

It is Sunday 13 December and Friday's dinner was never logged. DIARY → `‹` to `FRI 11`, the meal rows
are editable and the kitchen row's `+` is drawn. `+` on `DINNER` opens `ADD · FRI 11 · DINNER`, the food
is chosen at 220 g, `SAVE` writes a Friday row that adds to Friday's totals and not today's. Back on
Home, the next attempt pushes it; the web diary shows the row under Friday.

The same day's weigh-in, entered from that Friday's `WEIGH IN` row, stores 128.4 kg for 2026-12-11 and
queues `weight:2026-12-11`. On the next attempt `weight_entries` gains one row for that date with a
phone change time — which is exactly the column that is NULL on all three rows today.
