# self-hosted-sync

Status: **draft** — awaiting three owner decisions (D1 packaging, D2 the workouts gap, D3 auth).
Nothing is dispatched until they are answered; the cards exist and stay blocked.

## Why

The owner's request, 2026-12-11: *"build it into the app as an opt-in option: you can connect to a
self-hosted database … the details are in the repo … the API and everything should be the same as
what we see on HealthForge, just maybe a little bit more simplified to just health data. Of course,
the way I'm going to connect it is to the HealthForge database … and then we can get rid of the
HealthForge Lightphone application."*

Two things block that today. Lightfare's only permitted network path is Fat Secret search, stated as
a non-negotiable in `AGENTS.md`, so sync is a rule change and not a feature bolted on. And
HealthForge's write surface — the tRPC `diary.logQuickAdd` the LP3 client already uses — has no
client-supplied key, so a phone that retries a batch after a dropped response writes the row twice.

## What changes

- **HealthForge gains one additive router**, `device`, over the tables it already has
  (`diary_entries`, `water_entries`, `weight_entries`, `nutrition_plans`): a handshake, an idempotent
  push batch, and one read for targets. `diary_entries` gains `client_ref` and a unique index
  (migration 0009), which is the whole schema cost. Nothing existing changes shape or behaviour.
- **Lightfare gains a `SELF-HOSTED SYNC` section in Settings**, off on a fresh install: `SERVER`
  (type an origin), a disclosure before the first connect that names exactly what leaves the phone,
  and `SYNC NOW` with a one-line honest status. Pushed: food entries, water totals, weigh-ins.
  Pulled: the server's active plan targets. Local-only remains the resting state — the app never
  needs the server to read the diary.
- **One wire contract, written down**: `docs/sync-protocol.md` in this repo, versioned, with the
  exact procedures, payloads and failure semantics. HealthForge's implementation and Lightfare's
  client are both tested against it; that document is the definition of "the same API".
- **Self-hosting is documented in this repo**, next to the contract, so someone who wants a diary
  database of their own has one page to follow (decision D1 picks the packaging).
- **`healthforge/apps/light-phone` is retired** once sync is verified on the device — its nutrition
  and water surfaces are then duplicated by Lightfare, and the duplicate is the thing that rots
  (decision D2 covers what happens to its workout screens).

## Why not a fork

The earlier idea was a Lightfare fork talking to a bespoke backend. A fork splits the same schema
across two maintenance lines, so every future diary change lands twice or lands in one. Here the
phone stays Lightfare, the server stays HealthForge, and only a thin router is added. If the owner
later wants a standalone nutrition-only server, that is a packaging exercise over the same router
(`device` has no dependency on workouts, coach or progress), not a second implementation.

## Out of scope for v1

- Accounts, multi-user, OAuth, multi-device conflict resolution beyond "one profile, ref-keyed".
- Fasts, custom foods, meal skips and Fat Secret cache rows are **not** pushed in v1 (named in
  `design.md` as the next batch; fasts need the running-fast uniqueness rule decided first).
- Workouts, progress photos, coach chat, meal plans from MealForge.
- Any background or scheduled sync: nothing in this change runs while the panel is dark.

## Impact

| Surface | Change |
| --- | --- |
| `AGENTS.md` non-negotiable "network only for food lookup" | amended: a second opt-in network path, off by default, with its own disclosure |
| `tool/lighttool.toml` | `versionCode` bump at release time only, owner-gated |
| Room schema | one new table `sync_marks`; no change to existing entities |
| HealthForge schema | `diary_entries.client_ref` + unique index, migration 0009 |
| Permissions | none: `INTERNET` already declared for Fat Secret |
| Dependencies | none: the client is `HttpURLConnection` like `FatSecretClient`, not Ktor |

## Worked example (acceptance)

Owner turns sync on, types `http://isengard:8091`, presses `SYNC NOW`. Three entries logged on the
phone that day appear in HealthForge's web diary on the same date under the same meal, each naming
the food and its grams. Pressing `SYNC NOW` again adds nothing. The next morning the active plan
pushed by Coach that week is what the phone's target line shows, and the phone says
`TARGETS FROM SERVER` where it used to say `DAILY TARGETS`. Unplugging the server leaves every
screen readable and says `SERVER UNREACHABLE — N ENTRIES PENDING` on the sync row only.
