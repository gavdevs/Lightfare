# Lightfare sync protocol — v1

*Normative.* This file is the definition of "the same API" for a self-hosted diary. The client in
`tool/`, the HealthForge implementation (`apps/api/src/features/device/`) and the standalone
`lightfare-server` are all tested against it; if a change here is not in all of them, one of them is
wrong.

Protocol stays `1` while no client has shipped. The document is amended in place until then; after
the first release, any change to an existing field's meaning is protocol 2.

## Transport

The wire is tRPC v11's HTTP form, because HealthForge already speaks it and the Kotlin client side is
proven — `healthforge/apps/light-phone` ships this exact shape in `TrpcProtocol.kt`.

- Queries: `GET {origin}/trpc/{procedure}` with `?input=` + URL-encoded compact JSON, omitted when
  the procedure takes no input.
- Mutations: `POST {origin}/trpc/{procedure}` with `Content-Type: application/json` and the input
  JSON as the whole body — no envelope, no batch wrapper.
- Success: `200` with `{"result":{"data": <payload>}}`.
- Failure: non-2xx with `{"error":{"message":"<text>","json":{"message":"<text>"}}}` — both keys,
  because tRPC v10 and v11 clients read different ones and the phone reads either.
- `{origin}` is `http(s)://host[:port]` with no path. The phone refuses anything else before storing it.
- Timeouts: connect 8 s, read 15 s. No mutation is retried by the transport; retries are the queue's job.

## Versioning

`device.handshake` returns `protocol`. This document is protocol `1`. A client that receives any
other number names it and pushes nothing; a server that receives an unknown procedure answers the
tRPC "no procedure" error, which the client treats as a protocol mismatch.

Additive fields are allowed inside v1 (clients ignore unknown keys). Removing or repurposing one is
protocol 2.

## Optional auth

When the server sets `LIGHTFARE_SYNC_TOKEN`, every `device.*` procedure requires
`Authorization: Bearer <token>` and answers `401` without it. Unset (the default) means no auth, so
the server must be reachable only over a private network — a tailnet, a VPN, or a reverse proxy that
authenticates. The web app is unaffected either way.

## Data shapes

- `date`: local calendar day, `YYYY-MM-DD`, never a timestamp.
- `mealType`: `breakfast` | `lunch` | `dinner` | `snack`. The phone's `BREAKFAST`, `LUNCH`,
  `DINNER`, `SNACKS` map to those four, lowercased, with `SNACKS` → `snack`.
- `clientRef`: opaque string ≤ 64 chars, stable for the life of the row. The phone uses a UUID
  assigned when the row is created; rows created before sync existed use `lf:<rowId>:<createdAt>`.
- `clientUpdatedAt`: epoch milliseconds, the phone's clock, bumped on every local change to that row.
  It is the only ordering the server uses, and only to refuse an older write.
- Numbers are grams/millilitres/kilograms, canonical units only. `null` means "not reported"; `0`
  means a measured zero. No display units cross the wire.

## Sync model in one paragraph

The phone is always the local truth; the server is a durable copy and the source of plan targets.
Every local change writes a mark in `sync_marks` (`queued`), so a batch can be rebuilt after a crash,
a dead battery or a week offline. A push sends the queued marks; a pull reconciles a bounded window
of days so a change made on the web, or by Coach over MCP, reaches the phone. Nothing is ever blocked
on the network, and no local row is deleted because a push failed.

## Procedures

### `device.handshake` (query, no input)

```json
{
  "protocol": 1,
  "server": { "kind": "healthforge", "version": "0.x" },
  "capabilities": ["entries", "water", "weights", "targets", "days"],
  "today": "2026-12-11",
  "timezone": "America/Denver"
}
```

`capabilities` lets a smaller server say what it implements; the phone calls only what is advertised.
`today` is the server's local day, used to warn (never to correct) when phone and server disagree.

### `device.push` (mutation)

```json
{
  "entries": [
    {
      "clientRef": "9f2c…",
      "op": "upsert",
      "clientUpdatedAt": 1765468800000,
      "date": "2026-12-11",
      "mealType": "breakfast",
      "name": "Rolled oats, dry",
      "grams": 60,
      "quantityKind": "grams",
      "portionName": null,
      "sourceRef": "1100000",
      "totals": {
        "kcal": 233.4, "proteinG": 8.6, "carbsG": 39.7, "fatG": 4.2,
        "fiberG": 6.1, "sugarG": 0.6, "sodiumMg": 3.6,
        "micros": { "potassium_mg": { "name": "Potassium", "unit": "mg", "value": 220 } }
      }
    },
    { "clientRef": "1a4b…", "op": "delete", "clientUpdatedAt": 1765468900000 }
  ],
  "water": [{ "date": "2026-12-11", "ml": 1750, "clientUpdatedAt": 1765468800000 }],
  "weights": [{ "date": "2026-12-11", "kg": 84.2, "clientUpdatedAt": 1765468800000 }]
}
```

Every key is optional; an omitted list is an empty list.

`totals` are the entry's **whole-portion** values — what the phone shows on the row — not per 100 g.
A server that stores per-100 g snapshots divides once by the quantity; that conversion is exactly
invertible, and no server ever re-resolves a pushed entry against its own food catalogue.

Response:

```json
{
  "accepted": ["9f2c…"],
  "stale": [],
  "deleted": ["1a4b…"],
  "water": ["2026-12-11"],
  "weights": ["2026-12-11"],
  "rejected": [{ "clientRef": "7c0d…", "reason": "grams must be > 0" }]
}
```

Semantics the client relies on:

- **`upsert` is idempotent and ordered by `clientUpdatedAt`.** Replaying an identical batch writes
  nothing twice and answers `accepted`. A ref whose stored write is newer than the incoming one is
  answered in `stale` and the stored row is left alone; the phone marks it pushed and adopts the
  server's copy on the next `device.days` read.
- **`delete` is idempotent**: deleting an absent ref answers in `deleted`.
- **The batch is one transaction.** One rejected item does not stop the others committing; a failure
  to commit stores nothing from the batch.
- **`water` sets the day's total**, replacing whatever that day held, so a replay cannot stack
  glasses; an older `clientUpdatedAt` than the day's stored write is answered in `stale`.
- **`weights` upserts by date** — one weigh-in per day, same `stale` rule.
- `rejected` is per ref and final for that ref: the phone stops retrying it, keeps the local row, and
  shows the count and first reason on the sync row.

### `device.days` (query)

```json
{ "from": "2026-12-05", "to": "2026-12-11" }
```

```json
{
  "serverDate": "2026-12-11",
  "days": [
    {
      "date": "2026-12-11",
      "entries": [
        {
          "clientRef": "9f2c…", "updatedAt": 1765468800000,
          "mealType": "breakfast", "name": "Rolled oats, dry", "grams": 60,
          "quantityKind": "grams", "portionName": null,
          "totals": { "kcal": 233.4, "proteinG": 8.6 }
        }
      ],
      "deleted": ["3b7e…"],
      "waterMl": 1750,
      "weightKg": 84.2
    }
  ]
}
```

Range is at most 31 days. The automatic attempt on screen-open asks for the open day plus the
previous six; `SYNC NOW` and the diary's `SYNC DAY` are the owner asking, so the first reads the
whole 31 and the second reads the one open date (`from = to`). Entries whose
`clientRef` is null (logged on the web before device sync existed, or by MCP without a ref) are
**not** returned — the phone cannot merge a row it cannot key, and inventing a ref server-side would
turn every pull into a duplicate.

Reconcile rules on the phone, in order:

1. ref unknown locally → insert locally, mark `pushed`.
2. ref known and local mark is `queued` → local wins; the next push carries it.
3. ref known and server `updatedAt` > local mark `at` → adopt the server row, mark `pushed`.
4. ref listed in `deleted` and local mark is `pushed` → delete the local row.
5. water / weight for a day with no local `queued` mark → adopt.

An adopted row is the phone's own from then on: it keeps the server's totals and grams, keeps
`foodId` empty so nothing is looked up in the catalogue, and carries a per-100 g vector derived once
(`totals / grams * 100`) with the row. Editing its portion recomputes the totals from that vector and
queues one push of the same `clientRef` with a newer `clientUpdatedAt`.

### `device.state` (query, no input)

```json
{
  "serverDate": "2026-12-11",
  "targets": { "kcal": 2100, "proteinG": 160, "carbsG": 190, "fatG": 70, "netCarbCeilingG": 50 },
  "plan": { "name": "Week 3 cut", "weekStart": "2026-12-08" },
  "waterGoalMl": 2500,
  "weightKg": 84.2
}
```

`targets` and `plan` are `null` when the server has no active plan; the phone then keeps its locally
computed targets. `weightKg` is the server's most recent weigh-in — a fallback only; the phone's own
value wins for display.

## Failure vocabulary the phone renders

| Condition | Row text |
| --- | --- |
| no origin / sync off | `OFF` |
| all accepted | `SYNCED <YYYY-MM-DD>` |
| pending > 0 | `<n> ENTRIES PENDING` |
| connect/read failure, DNS failure, 5xx | `SERVER UNREACHABLE — <n> PENDING` |
| 401 | `TOKEN REFUSED` |
| handshake protocol ≠ 1 | `SERVER SPEAKS PROTOCOL <n>` |
| an explicit sync against a server advertising no `days` | `SERVER HAS NO HISTORY` |
| any `rejected` | `<n> REJECTED — <first reason>` |

Nothing in that table is a dialog, and none of it removes data from the phone.

## Self-hosting

A server is any process that implements these four procedures over the tables a diary already needs
(`diary_entries`, `water_entries`, `weight_entries`, `nutrition_plans`). Two are maintained:

- **`lightfare-server`** — the small dedicated one, nutrition only, built for this contract.
- **HealthForge** — the full app; it serves the same `device.*` surface and can run nutrition-only.

See `docs/self-hosting.md` in this repo for the one-command paths.
