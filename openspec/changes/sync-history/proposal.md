# sync-history

Status: draft — phone half of "Lightfare cannot see past days" (owner, 2026-12-11).

## Why

Owner: *"I'm not seeing previous days … if I go to Monday and Tuesday, I don't see any information
for those days, even though they are logged in HealthForge."* And: *"I'd like a sync button when I'm
going through the diary."*

Two separate gaps. The pull window is seven days, so a history older than a week is never asked for.
And rows logged on the web carry no `client_ref`, so the server omits them entirely — fixed on the
server by `backfill-device-refs` (migration 0010), which cannot land on this phone until it can ask
for a wider window and adopt what arrives.

## What changes

- **An explicit sync pulls 31 days**, the contract's cap; the automatic foreground attempt stays at
  the open day plus six, so a routine app-open is unchanged.
- **A `SYNC DAY` control in the diary day bar**, selectable with the wheel, that pulls that single
  day. It appears when the day holds no local entries and sync is on, and reads `SYNCING` while it
  runs. When the day already has local entries the control is absent, not disabled.
- **Adopted rows stay editable**: the phone derives a per-100 g vector from the row's totals and
  grams (exactly invertible), so a web-logged entry can be re-portioned on the phone and pushed back
  on the same ref.
- **The settings `SYNC NOW` row keeps working** and now means the 31-day window; its status line is
  unchanged.

## Out of scope

- Any change to the server. No new procedure: `SYNC DAY` is `device.days` with `from = to`.
- Photos, fasts, custom foods, meal skips (still not in the contract).
- Automatic background sync of history.

## Worked example

Monday 2026-12-07 holds 25 rows in HealthForge and none on the phone. Opening DIARY on that date
shows the meal rows empty plus `SYNC DAY`. Pressing it: the 25 rows appear under their meals with
their grams and totals, the day's kcal line matches the web, and `SYNC DAY` disappears because the
day now has entries.
