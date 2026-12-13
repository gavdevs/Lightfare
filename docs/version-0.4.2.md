# Build 0.4.2

Three things the owner asked for on 2026-12-13, and one rule behind them.

**Any day the diary can show can be logged.** The meal row's `+` is drawn on past days, not only today,
and it opens the add flow for the day on screen. That flow now names the day it writes — `ADD · SAT 12 ·
LUNCH` — and on a day before today the floating plus opens the chooser (`ADD TO · SAT 12`) with the four
meals and `WEIGH IN`, so a weigh-in can be logged for a past date. Today is unchanged: the plus still
opens the meal the clock is in.

**Every weigh-in is queued, and the old ones are sent.** Settings' `WEIGHT` row opens the weigh-in screen
instead of editing the body weight inline, so `logWeight` is the only writer of both the row and its sync
mark. The queue now backfills weigh-ins that carry no mark — `logWeight` only began marking on 2026-12-11,
so anything logged before that had never been sent — and the status line reads `N PENDING` because a
weigh-in is what is usually waiting.

**The menu row reads `LOG`,** not `LOG FOOD`: the same destination logs weight and water too.

Behind that, the sync half of 0.4.1's promise: an explicit sync asks for the contract's 31 days, the diary
day bar carries `SYNC DAY` for a day the phone knows nothing about, and an adopted web-logged row stays
editable at a new quantity. The user database moves to v12 for one additive, nullable column.

345 tests pass; the SDK trees are byte-identical to upstream v0.4.2; the release builds with Light's own
command and flags.
