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

A build that talks to Fat Secret reads credentials from `~/.config/lightfare/fatsecret.env`
(`FATSECRET_CLIENT_ID`, `FATSECRET_CLIENT_SECRET`), which is outside the repository and never committed. A
build without that file fails loudly unless `-PallowNoFatSecret=true` is passed, which produces a
bundled-catalogue-only binary.

## Fat Secret and the proxy

Fat Secret's terms require tokens to be minted from a proxy and calls to come from an approved address, so the
**distributed** build must not carry the client secret — it goes through `api/`, a Cloudflare Worker that holds
the credentials, caches the token and the answers, and passes Fat Secret's own JSON through. A personal build
may inject the credentials at build time and talk to Fat Secret directly.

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
