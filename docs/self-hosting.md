# Self-hosting a diary database for Lightfare

Lightfare works completely on its own. Everything in this page is optional, and until you turn it on
in Settings the app makes no request except Fat Secret search, which is itself off by default.

## What the server is for

- Your diary survives the phone: entries, water and weigh-ins land in a database you own and can
  query, back up or move.
- Targets can come from your own plan instead of the phone's local computation.
- It changes nothing about how the phone behaves offline: the local database is still the truth, the
  server is a copy that catches up when there is a connection.

It is a diary archive, not an account. There are no users, no sign-up, no password reset, and no
token unless you set one.

## Option A — `lightfare-server` (the small one)

One process, one SQLite file, no dashboard, no accounts. This is the one to run if all you want is
your nutrition data in a database you own.

```sh
git clone https://github.com/gavdevs/lightfare-server && cd lightfare-server
docker compose up -d          # http://<host>:8093, database in ./data/lightfare.db
```

Then in Lightfare: **Settings → SELF-HOSTED SYNC → SERVER → `http://<host>:8093`**.

## Option B — HealthForge (the full app)

HealthForge serves the same sync surface over the tables its diary already uses, so a phone can point
at either server interchangeably. Pick this one if you already run HealthForge for its web diary,
workouts or coach.

```sh
git clone https://github.com/gavdevs/healthforge && cd healthforge
docker compose up -d          # web UI + API on :8091, data in ./data
```

Then: **Settings → SELF-HOSTED SYNC → SERVER → `http://<host>:8091`**. Run the image with
`LIGHTFARE_PROFILE=nutrition` to mount only the diary, foods, water, weight and plans routers.

## Auth, in both cases

Neither server has accounts. Expose it only on a private network — Tailscale, a VPN — or behind a
reverse proxy that authenticates. If the phone must reach it over the open internet, set
`LIGHTFARE_SYNC_TOKEN` on the server and the same value under `SERVER → TOKEN` on the phone; a wrong
or missing token is refused with nothing written.

## Option C — bring your own server

The contract is `docs/sync-protocol.md`: four procedures (`device.handshake`, `device.push`,
`device.days`, `device.state`) over the columns of a diary. Anything that answers them is a valid
server; the phone cannot tell the difference. Two things make a hand-written server safe to trust:
`device.push` is idempotent per `clientRef` and ordered by `clientUpdatedAt` (so a retry can never
duplicate or rewind a row), and `device.days` never invents a `clientRef` for a row the phone did not
write.

## What the server stores

| Table | Holds |
| --- | --- |
| `diary_entries` | one row per logged food: date, meal, name, grams, the nutrient totals the phone showed, `client_ref`, `client_updated_at` |
| `water_entries` | one row per day, millilitres |
| `weight_entries` | one row per day, kilograms |
| `nutrition_plans` | your active targets, if you push one |

Nothing stores the phone's food catalogue, Fat Secret cache rows, fasts, meal skips or custom foods.

## Backups

One file: `./data/lightfare.db` (or `healthforge.db` for the full app). Copy it while the container
is stopped, or use `sqlite3 data/lightfare.db ".backup /somewhere/lightfare-$(date +%F).db"` while it
runs.
