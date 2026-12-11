# self-hosted-sync — design and open decisions

## Owner decisions this change is waiting on

| # | Question | Recommendation | Why |
| --- | --- | --- | --- |
| D1 | Where does the "simplified self-hosted database" live? | Not a second server: HealthForge gets a `nutrition` profile (`LIGHTFARE_PROFILE=nutrition`) that mounts only the nutrition routers, plus a `docker-compose.nutrition.yml`, and this repo documents that path. | The router is already nutrition-only, so a "simplified" server is the same code with a smaller router set. A second implementation is the one thing that reliably drifts from "the API should be the same". |
| D2 | `healthforge/apps/light-phone` does workouts, band sets and coach prescriptions; Lightfare does not. | Delete it after sync is verified on the device, accepting no phone workout logging until Lightfare grows a workouts screen; keep the repo's web/MCP workout surfaces untouched. | Retiring it early loses a real capability; keeping it forever keeps two clients on one schema. |
| D3 | Does the sync surface require a credential? | Optional shared bearer token: `LIGHTFARE_SYNC_TOKEN` unset (default) = no auth, tailnet/VPN only, exactly as HealthForge ships today. Set = the `device.*` procedures require `Authorization: Bearer`. | HealthForge has no auth at all (`publicProcedure` everywhere). Adding a token only to the new router is cheap and does not pretend to be an account system. |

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
           state TEXT,            -- queued | pushed | tombstone | tombstone_pushed
           at INTEGER)
```

`entries`, `water` and `weights` are read by joining nothing: a row is pending when it has a
`created_at`/`updated_at` newer than its mark, or no mark at all.

Deletes: Lightfare hard-deletes an entry row, so a delete after a push needs a tombstone or the
server keeps a phantom. `deleteEntry` writes a `tombstone` mark in the same transaction; the next
push sends `op: "delete"` for that ref. Tombstones are pruned 30 days after `tombstone_pushed`.

## Target precedence

`TargetEntity` is computed locally today from stats and preset. When the server's active plan
supplies targets, the phone stores them with `source = "server"` and renders `TARGETS FROM SERVER`;
a locally driven settings change clears that flag and returns to the local computation. The plan is
never silently mixed: it is the server's four numbers or the phone's, and the row says which.

## Battery and lifecycle

`SYNC NOW` is the only trigger in v1. It runs from the button's own scope on `Dispatchers.IO`, is
cancelled in `onAppPause`, and nothing re-arms it. No ticker, no retry loop, no work while the panel
is dark — the `resumed` gate in `ToolEntryPoint` applies exactly as it does to search.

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
