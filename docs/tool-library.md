# Tool Library listing

The text submitted with the build, kept here so the listing and the app stay in step.

## Description (markdown, 998 characters — the form allows 1,000)

```markdown
**Lightfare** is a nutrition diary for the Light Phone III. Open it, log what you ate, close it — no feed, no streaks, no nudges.

**The day**
- calories left, macros, and each macro's share of the day
- the diary by meal, drill-down accordions, any entry editable or deletable
- water, weight, and an optional fasting timer with completed-fast history

**On the phone**
A full USDA catalogue ships inside the app and the diary is a local database, so reading or editing a day never needs a connection. Rows say where they came from: `USDA FOODDATA CENTRAL` or `POWERED BY FAT SECRET`.

**Online search is opt-in**
A fresh install makes no request. Settings carries `FAT SECRET SEARCH`, off by default; turning it on names what leaves the phone — search words, a barcode, a food's id — and says meals, weight, fasts and history never do.

**No accounts, analytics or ads.** Fat Secret's token is minted server-side by the open-source proxy in `api/`, so the APK holds no credential. MIT, Light SDK.
```

## Tagline

A diary you open, write in, and close — with the food database on the phone instead of in a cloud.

## Tags

Health · Food & Drink · Lifestyle · Offline · Open Source · Privacy

## Screenshots

In `docs/screenshots/`, captured from `0.2.0` on a Light Phone III at 1080×1240:

| file | what it shows |
|---|---|
| `01-diary.png` | a day's meals as accordions, lunch expanded to its nine entries |
| `02-home.png` | calories left, the three macro rows, and each macro's share of the day |
| `03-fasting.png` | the current fast, the window control and completed-fast history |
| `04-settings.png` | units, body, and `FAT SECRET SEARCH` off with its one-line explanation |

## Claims this listing makes, and where each is checked in the repo

| claim | where |
|---|---|
| a USDA catalogue ships in the app | `tools/build-foods-db/`, `foods.db` asset |
| no network request until opt-in | `data/remote/RemoteFoodSearch.kt`, gated by `fatSecretEnabled` |
| the disclosure names what leaves | `ui/SettingsScreen.kt`, `BEFORE YOU TURN THIS ON` |
| no credential in the build | `tool/build.gradle.kts` writes empty id and secret; `api/` holds them as Worker secrets |
| the proxy is open source | `api/src/index.js`, deployed at https://lightfare.loosewire.dev |
| no analytics, no account | no such dependency in `tool/build.gradle.kts`; `:tool:lightSdkValidateDependencies` passes |
