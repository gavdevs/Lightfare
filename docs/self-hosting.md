# Self-hosting a diary database for Lightfare

Status: draft — the packaging choice (D1) is pending; this page describes the recommended path.

Lightfare works completely on its own. Everything in this page is optional, and until you turn it on
in Settings the app makes no request except Fat Secret search, which is itself off by default.

## What the server is for

- Your diary survives the phone: entries, water and weigh-ins land in a database you own and can
  query, back up or move.
- Targets can come from your own plan instead of the phone's local computation.

It is a diary archive, not an account. There are no users, no sign-up, no password reset, and no
token unless you set one.

## Option A — HealthForge (recommended)

HealthForge is the reference implementation, and Lightfare's sync is a thin router over the tables
HealthForge already has, so this is the one path that cannot drift from "the same API".

```sh
git clone https://github.com/gavdevs/healthforge && cd healthforge
docker compose up -d          # web UI + API on :8091, data in ./data
```

Then in Lightfare: **Settings → SELF-HOSTED SYNC → SERVER → `http://<host>:8091`**.

HealthForge ships no authentication, so expose it only on a private network (Tailscale, a VPN) or
behind a reverse proxy that authenticates. If you want the phone to carry a shared secret, set
`LIGHTFARE_SYNC_TOKEN` on the server and the same value under `SERVER → TOKEN` on the phone.

### Nutrition-only profile

If you do not want workouts, progress photos or the coach surfaces, run the same image with
`LIGHTFARE_PROFILE=nutrition`: only the diary, foods, water, weight and plans routers are mounted.
Same database, same wire contract, smaller surface.

## Option B — bring your own server

The contract is `docs/sync-protocol.md`: three procedures (`device.handshake`, `device.push`,
`device.state`) over five columns of diary data. Anything that answers them is a valid server; the
phone cannot tell the difference. If you write one, run the contract tests in
`tool/src/test/kotlin/.../SyncContractTest.kt` against it before trusting it with your diary.

## What the server stores

| Table | Holds |
| --- | --- |
| `diary_entries` | one row per logged food, with the name, grams and nutrient snapshot the phone showed |
| `water_entries` | one row per day, millilitres |
| `weight_entries` | one row per day, kilograms |
| `nutrition_plans` | your active targets, if you push one |

Nothing stores the phone's food catalogue, Fat Secret cache rows, fasts, meal skips or custom foods.

## Backups

One file: `./data/healthforge.db` (SQLite). Copy it while the container is stopped, or use
`sqlite3 data/healthforge.db ".backup /somewhere/healthforge-$(date +%F).db"` while it runs.
