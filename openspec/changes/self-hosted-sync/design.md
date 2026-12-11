# self-hosted-sync — design and open decisions

## Owner decisions (answered 2026-12-11)

| # | Answer | Consequence |
| --- | --- | --- |
| D1 | **A separate, simplified server repo** — `lightfare-server` — so anyone who wants to self-host nutrition data has a small thing to run. The owner does **not** intend to run it himself. | New repo, nutrition only, implements `docs/sync-protocol.md` v1. HealthForge keeps its own `device.*` surface (already built) because that is what the phone talks to on the owner's box; the `nutrition` profile there stays as a bonus, not the self-host story. |
| D2 | **Keep `healthforge/apps/light-phone` in the repo.** The owner plans a workout app, will get it working, then connect it to HealthForge; what he learns will improve the HealthForge MCP surface and schema. | Nothing is deleted in this change. Workouts stay out of Lightfare's scope and out of this contract. |
| D3 | **Optional bearer token**, as recommended. | `LIGHTFARE_SYNC_TOKEN` unset = no auth, private network only; set = `device.*` needs the header. No accounts. |
| D4 | **Offline-first is the point, not a fallback**: log and read while disconnected, sync on reconnection. | The queue, the foreground attempt and the `device.days` reconcile below are requirements, not extras. |

## The contract is the artifact

`docs/sync-protocol.md` is normative. It fixes:

- tRPC wire form, reused because HealthForge already speaks it and the LP3 client proved the client
  side in Kotlin: `GET /trpc/device.handshake`, `GET /trpc/device.state?input=…`,
  `POST /trpc/device.push`, envelope `{result:{data:…}}` / `{error:{message:…}}`.
- `protocol: 1`. A server that answers a different number is refused with one line naming it —
  the client does not guess.
- The only failure vocabulary the phone renders: unreachable, refused (401), protocol mismatch,
  rejected entries (per-ref reason). Everything else is "unreachable" and the batch stays pending.

## Why idempotency is the first requirement, not a nicety

Every write path in HealthForge today is `publicProcedure` with no client key. A phone on a train
loses the response, not the request. Without a ref, `SYNC NOW` twice is a doubled day, and the owner
cannot tell a sync bug from a logging mistake. So `clientRef` is assigned **on the phone at log
time** (a UUID stored with the row), not at push time, and HealthForge enforces uniqueness on
`(profile_id, client_ref)`. Re-pushing an already-accepted ref returns it in `duplicates`, which the
phone marks pushed and shows as nothing at all.

Entries logged before this change have no UUID. Their ref is derived deterministically —
`lf:<entry id>:<created_at>` — so the backfill is stable across retries and needs no migration of
existing rows.

## Why entries are pushed as snapshots

HealthForge's `diary_entries` already stores a per-entry snapshot (name, per-100 g values, macro
totals) precisely so later food-database edits never rewrite history. Lightfare's `EntryEntity` is
also fully denormalised. So the push carries the values the phone shows, not a food id the server
would have to resolve; the two catalogues (USDA fdcId-keyed on the phone, `foods.id`-keyed on the
server) never have to agree for a diary to be correct.

`sourceRef` rides along when the row came from USDA, so a later server-side pass can link the
snapshot to a real `foods` row without changing the diary. That is additive and not v1 work.

## Data model on the phone

One new table, so nothing that the `ui-choice` change is touching gets re-opened:

```
sync_marks(ref TEXT PRIMARY KEY,   -- clientRef or "water:<date>" / "weight:<date>"
           kind TEXT,             -- entry | water | weight
           state TEXT,            -- queued | pushed | tombstone | tombstone_pushed | rejected
           at INTEGER)            -- last local change, epoch ms == clientUpdatedAt
```

`at` is the row's change time on the wire: every local edit bumps it, so the server can refuse an
older write and the pull can tell which copy is newer without a second column on `EntryEntity`.

A row is pending when its mark is missing or `queued`. `rejected` rows stay local and are not
retried until they are edited again — an edit clears the reason and re-queues them.

Deletes: Lightfare hard-deletes an entry row, so a delete after a push needs a tombstone or the
server keeps a phantom. `deleteEntry` writes a `tombstone` mark in the same transaction; the next
push sends `op: "delete"` for that ref. Tombstones are pruned 30 days after `tombstone_pushed`.

## Offline queue and reconnect (owner's D4)

The queue is the feature. The phone never waits for the server: `DiaryRepository.log` writes the row
and its `queued` mark in one transaction, and the screen renders from SQLite. That holds for a day
off or a week off, and it holds across a crash because the mark is in the database, not in memory.

**When a sync is attempted:**

1. `SYNC NOW` pressed.
2. Screen open (`onScreenShow`) while sync is on **and** (anything is queued **or** the last attempt
   was more than an hour ago). One attempt, then nothing until the next open.

**Why not a connectivity callback:** `getSystemService(` and `registerReceiver(` are blocked calls in
the SDK plugin validator, so `ConnectivityManager` is not available to the tool. `ACCESS_NETWORK_STATE`
being an allowed permission does not help. The honest trigger is therefore "the next time the panel
is lit", which for a glance app is several times a day — and it stops dead when the app pauses.

A failed attempt ends the attempt: no backoff loop, no retry timer. The owner sees
`SERVER UNREACHABLE — N PENDING` and the queue is intact.

**A sync is two calls, push then pull:** `device.push` with the queued marks, then `device.days` over
the open day plus six back, then `device.state` for targets. The pull is what makes a web-side or
Coach-side edit appear on the phone, and it is bounded so a first sync after a year offline is still
seven days of JSON, not a year.

## Target precedence

`TargetEntity` is computed locally today from stats and preset. When the server's active plan
supplies targets, the phone stores them with `source = "server"` and renders `TARGETS FROM SERVER`;
a locally driven settings change clears that flag and returns to the local computation. The plan is
never silently mixed: it is the server's four numbers or the phone's, and the row says which.
Server targets are cached, so the morning after a pull they render with no network at all.

## Battery and lifecycle

Both triggers run on `Dispatchers.IO` in a scope owned by the screen, are cancelled in `onAppPause`,
and nothing re-arms them. No ticker, no retry loop, no work while the panel is dark — the `resumed`
gate in `ToolEntryPoint` applies exactly as it does to search.

## Failure lines (the whole vocabulary)

| State | Row reads |
| --- | --- |
| never configured | `SELF-HOSTED SYNC` / `OFF` |
| configured, nothing pending, last push ok | `SYNCED <day>` |
| configured, N pending | `N ENTRIES PENDING` |
| server unreachable / timeout | `SERVER UNREACHABLE — N PENDING` |
| 401 | `TOKEN REFUSED` |
| protocol ≠ 1 | `SERVER SPEAKS PROTOCOL <n>` |
| per-entry rejection | `N REJECTED — <first reason>` |

Every one of them sits on the sync row; none opens a dialog, and none blocks the diary.
