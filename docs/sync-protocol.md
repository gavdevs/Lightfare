# Lightfare sync protocol — v1

*Normative.* This file is the definition of "the same API" for a self-hosted diary. The client in
`tool/` and the server implementation in HealthForge (`apps/api/src/features/device/`) are both
tested against it; if a change here is not in both, one of them is wrong.

Status: draft, pending owner decisions D1–D3 in
`openspec/changes/self-hosted-sync/design.md`.

## Transport

The wire is tRPC v11's HTTP form, because the server already speaks it and because the Kotlin client
side is proven — `healthforge/apps/light-phone` ships this exact shape in `TrpcProtocol.kt`.

- Queries: `GET {origin}/trpc/{procedure}` with `?input=` + URL-encoded compact JSON, omitted when
  the procedure takes no input.
- Mutations: `POST {origin}/trpc/{procedure}` with `Content-Type: application/json` and the input
  JSON as the whole body — no envelope, no batch wrapper.
- Success: `200` with `{"result":{"data": <payload>}}`.
- Failure: non-2xx with `{"error":{"message": "<text>"}}`. Zod validation failures arrive as a JSON
  array inside `message`; show the first issue's `message`.
- `{origin}` is `http(s)://host[:port]` with no path. The phone refuses anything else before storing it.
- Timeouts: connect 8 s, read 15 s. No mutation is retried by the transport.

## Versioning

`device.handshake` returns `protocol`. This document is protocol `1`. A client that receives any
other number names it and pushes nothing; a server that receives an unknown procedure answers the
tRPC "no procedure" error, which the client treats as a protocol mismatch.

Additive fields are allowed inside v1 (clients ignore unknown keys). Anything that changes an
existing field's meaning, or removes one, is protocol 2.

## Optional auth

When the server sets `LIGHTFARE_SYNC_TOKEN`, every `device.*` procedure requires
`Authorization: Bearer <token>` and answers `401` without it. Unset (the default) means no auth, so
the server must be reachable only over a private network — a tailnet, a VPN, or a reverse proxy that
authenticates. The web app is unaffected either way.

## Data shapes

- `date`: local calendar day, `YYYY-MM-DD`, never a timestamp.
- `mealType`: `breakfast` | `lunch` | `dinner` | `snack`. The phone's `BREAKFAST`, `LUNCH`,
  `DINNER`, `SNACKS` map to those four, lowercased, with `SNACKS` → `snack`.
- Numbers are grams/millilitres/kilograms, canonical units only. `null` means "not reported";
  `0` means a measured zero. No display units cross the wire.
- `clientRef`: opaque string ≤ 64 chars, stable for the life of the entry. The phone uses a UUID
  assigned at log time; rows created before this change use `lf:<rowId>:<createdAt>`.

## Procedures

### `device.handshake` (query, no input)

```json
{
  "protocol": 1,
  "server": { "kind": "healthforge", "version": "0.x" },
  "capabilities": ["entries", "water", "weights", "targets"],
  "today": "2026-12-11",
  "timezone": "America/Denver"
}
```

`capabilities` lets a smaller server say what it implements; the phone only uses what it advertises.
`today` is the server's local day, used to warn (not to correct) when the phone and server disagree.

### `device.push` (mutation)

```json
{
  "entries": [
    {
      "clientRef": "9f2c…",
      "op": "log",
      "date": "2026-12-11",
      "mealType": "breakfast",
      "name": "Rolled oats, dry",
      "grams": 60,
      "quantityKind": "grams",
      "portionName": null,
      "sourceRef": "1100000",
      "snapshot": {
        "kcal": 233.4,
        "proteinG": 8.6,
        "carbsG": 39.7,
        "fatG": 4.2,
        "fiberG": 6.1,
        "sugarG": 0.6,
        "sodiumMg": 3.6,
        "micros": { "potassium_mg": { "name": "Potassium", "unit": "mg", "value": 220 } }
      }
    },
    { "clientRef": "1a4b…", "op": "delete" }
  ],
  "water": [{ "date": "2026-12-11", "ml": 1750 }],
  "weights": [{ "date": "2026-12-11", "kg": 84.2 }]
}
```

Every key is optional; an omitted list is an empty list. The whole batch is one transaction — one
rejected entry rejects nothing else, but nothing is half-written.

Response:

```json
{
  "accepted": ["9f2c…"],
  "duplicates": ["8e11…"],
  "deleted": ["1a4b…"],
  "water": ["2026-12-11"],
  "weights": ["2026-12-11"],
  "rejected": [{ "clientRef": "7c0d…", "reason": "grams must be > 0" }]
}
```

Semantics that the client relies on:

- **`op: "log"` is idempotent on `clientRef`.** A ref already stored is answered in `duplicates` and
  the row is not written again. The server enforces this with a unique index on
  `(profile_id, client_ref)`, not with a read-then-write race.
- **`op: "delete"` is idempotent too**: deleting an absent ref answers in `deleted`.
- **Entries are snapshots.** `snapshot` is what the phone showed; the server never re-resolves it
  against its own food catalogue, so the two catalogues never have to agree.
  `quantityKind: "portion"` also sends `portionName` for display.
- **`water` sets the day's total**, replacing whatever that day held (the phone keeps one row per
  day), so a retry cannot stack glasses.
- **`weights` upserts by date** — one weigh-in per day, as the server's own unique index requires.
- `rejected` is per ref and final: the phone stops retrying that ref and shows the count and first
  reason on the sync row. It does not delete the local row.

### `device.state` (query)

```json
{ "pending": 0 }
```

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
computed targets. `weightKg` is the most recent weigh-in the server holds (the phone's own value wins
for display; this is only a fallback when the phone has never weighed).

## Failure vocabulary the phone renders

| Condition | Row text |
| --- | --- |
| no origin / sync off | `OFF` |
| all accepted | `SYNCED <YYYY-MM-DD>` |
| pending > 0 | `<n> ENTRIES PENDING` |
| connect/read failure, DNS failure, 5xx | `SERVER UNREACHABLE — <n> PENDING` |
| 401 | `TOKEN REFUSED` |
| handshake protocol ≠ 1 | `SERVER SPEAKS PROTOCOL <n>` |
| any `rejected` | `<n> REJECTED — <first reason>` |

Nothing in that table is a dialog, and none of it removes data from the phone.

## Self-hosting

A server is any process that implements these three procedures over the tables the diary already
needs (`diary_entries`, `water_entries`, `weight_entries`, `nutrition_plans`). The reference
implementation is HealthForge; see `docs/self-hosting.md` for the one-command path and what the
server stores on disk.
