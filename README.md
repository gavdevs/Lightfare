# Lightfare

A nutrition diary for the Light Phone III — calories, macros, micros, meals, water, weight and fasting —
built as an official Light SDK tool (`dev.loosewire.lightfare`).

**Local-first.** The diary is a local SQLite database and the bundled catalogue (USDA FoodData Central SR
Legacy, public domain) lives inside the app, so reading or editing a day never needs a connection. The one
network path is food lookup: search, food detail and barcode come from Fat Secret, and every fetched food is
cached locally before it can be logged. No account, no sign-in, no analytics, no telemetry, no other host.

## Screens

Home · Diary · Quick add · Fasting · Settings, in a fixed five-slot footer with back at the top left on every
page. Opening a logged entry swaps the footer for delete and save. The diary groups a day by meal in
accordions you can drill into; water, weight and fasting each have their own entry screens.

## Data rules

- Grams and millilitres are the only stored units; oz, lb, fl oz and cups are conversions at render time.
- Missing is `null`, never zero: a food that does not report vitamin D says so instead of claiming none.
- All maths — targets, conversions, macro splits, fasting windows, net carbs — is pure functions in
  `domain/`, covered by JVM unit tests, with rounding only at display.

## Building

```bash
export PATH="/usr/sbin:/usr/bin:$PATH"
export ANDROID_HOME=$HOME/.local/share/light-tern-toolchain/android-sdk
export JAVA_HOME=$HOME/.local/opt/temurin21

./gradlew :tool:testDebugUnitTest            # domain tests
./gradlew :tool:assembleDebug                # APK at tool/build/outputs/apk/debug/
./gradlew :tool:lightSdkValidateDependencies # dependency allowlist and import policy
```

A direct-mode build (`-PfatSecretDirect=true`) reads credentials
(`FATSECRET_CLIENT_ID`, `FATSECRET_CLIENT_SECRET`), which is outside the repository and never committed. A
build without that file fails loudly unless `-PallowNoFatSecret=true` is passed, which produces a
bundled-catalogue-only binary.

## The API, spelled out

The app talks to a small open-source API that lives in this repository at **`api/`** (see
`api/README.md`). It exists for exactly one reason: Fat Secret's terms require the OAuth token to be minted
from a server and require calls to come from an approved address, so the credential cannot ship inside an
APK.

It is deployed at **https://lightfare-api.wise-joy6279.workers.dev** as a Cloudflare Worker — one JavaScript
file, no build step, no framework, no database of its own. Every line of it is in `api/src/index.js`.

| the app calls | the proxy does | cached for |
|---|---|---|
| `GET /v1/search?q=&page=` | `foods.search.v3` | 10 minutes |
| `GET /v1/food/{id}` | `food.v3` | 7 days |
| `GET /v1/barcode/{code}` | `food.barcode.find-by-id.v3` | 30 days |
| `GET /v1/health` | reports whether its credentials are configured | — |

Responses are Fat Secret's own JSON, unchanged. Errors are a small fixed set — `not_configured`,
`rate_limited`, `unknown_barcode`, `bad_request`, `not_found` — which the app turns into its one-line
notices.

**What the proxy keeps:** the Fat Secret client id and secret, as Worker secrets; a cached OAuth token; the
cached responses above; and a counter of the day's upstream calls so it degrades politely instead of being
cut off. **What it does not keep:** request logs, IP addresses, user ids, or anything that links one search to
another. There is no analytics and no third-party code in it.

**Verify it yourself:** the health endpoint answers without credentials (`{"ok":true,...}`), and the whole
service can be run locally with `cd api && npx wrangler dev`. Anyone can deploy their own copy and point a
build at it with `-PlightfareApiUrl=` — the app has no dependency on this particular deployment.

**Opt-in.** A fresh install makes no network calls at all: search reads the bundled catalogue, and Settings
carries a `FAT SECRET SEARCH` row that is off until the owner turns it on, behind a panel that names the only
three things that leave the phone — the words typed into a search, a barcode, and the id of a food opened —
and states that meals, weight, fasts, water and history never do.

A personal build may instead inject credentials at build time and talk to Fat Secret directly
(`-PfatSecretDirect=true`); that path is not used for distribution.


## Layout

`tool/` is the product. `sdk/`, `plugin/`, `lint-rules/` and `builder/` are untouched upstream code from
[lightphone/light-sdk](https://github.com/lightphone/light-sdk) v0.4.2, kept so this fork can follow upstream.
`api/` is the Fat Secret proxy. Specs live in `openspec/` and `AGENTS.md` holds the non-negotiables.

## Privacy

Nothing leaves the device except the text of a food search, a barcode, or the id of a food the user opened.
Diet, weight, fasting, water and history stay in the local database, which the user can back up to a file.

## Status and licence

Personal testing build, under the Tool Library's rules on local-first behaviour, open source and disclosure.
MIT, © The Light Phone, inherited from the SDK; see `LICENSE` and `TOOL_GUIDELINES.md`.
