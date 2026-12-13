# Tool Library listing

The text submitted with the build, kept here so the listing and the app stay in step.

## Description

The description lives in `docs/listing-description.md` — real markdown (headings, bullets, inline code), 996 characters against the form's 1,000 limit. Their field says "Markdown is supported", so paste that file's contents as-is.

## Tagline

A diary you open, write in, and close — with the food database on the phone instead of in a cloud.

## Tags

Health · Food & Drink · Lifestyle · Offline · Open Source · Privacy

## Screenshots

In `docs/screenshots/`, captured from `0.4.0` on a Light Phone III (`LP3LHMA551300516`) at 1080×1240,
installed from the release APK. Recapture them whenever a round changes the layout, before submitting:

| file | what it shows |
|---|---|
| `01-diary.png` | a day's meals as accordions, breakfast expanded to its entry with `SKIP` |
| `02-home.png` | calories left, the three macro rows, and each macro's share of the day |
| `03-fasting.png` | the fast not yet started, the window control, the alarm, seven days of history |
| `04-settings.png` | units, body, and `FOOD OPENS IN` |
| `05-menu.png` | the ellipsis menu: the app's places as rows, `TODAY` marked |
| `06-food.png` | the one food panel on a logged entry: amount band, unit, per-100 g table, save and delete |

## Claims this listing makes, and where each is checked in the repo

| claim | where |
|---|---|
| a USDA catalogue ships in the app | `tools/build-foods-db/`, `foods/parts.json` asset |
| no network request until opt-in | `data/remote/RemoteFoodSearch.kt`, gated by `fatSecretEnabled` |
| the disclosure names what leaves | `ui/SettingsScreen.kt`, `BEFORE YOU TURN THIS ON` |
| no credential in the build | `tool/build.gradle.kts` writes empty id and secret; `api/` holds them as Worker secrets |
| the proxy is open source | `api/src/index.js`, deployed at https://lightfare.loosewire.dev |
| the proxy keeps no request logs, no stored IPs, no identifiers | `api/src/index.js` has no `console.*` call at all; the client IP reaches only a per-isolate in-memory `Map` used as a one-minute rate-limit bucket and is never written to KV; the only persistent counters are a bare daily call count and the lookup cache |
| no analytics, no account | no such dependency in `tool/build.gradle.kts`; `:tool:lightSdkValidateDependencies` passes |
| every choice is a full-page list, nothing cycles | `ui/PickerScreen.kt`; `grep -rn "fun cycle" tool/src/main/kotlin` is empty |
| amounts are typed, `−`/`+` only nudge | `ui/AmountEdit.kt`, `domain/AmountEdit.kt`, `domain/Portions.kt` (5 g / 0.5 oz / 0.5 serving / 1 portion) |
| every household portion is offered | `domain/EntryDetail.unitChoices`, `data/Daos.kt#portions` |
| fasting can be switched off entirely | `data/FastingFeature.kt`, `ui/Footer.kt#footerSlots`, `ui/SettingsScreen.kt` |
| one panel for adding and for editing a logged food | `ui/EntryEditScreen.kt` (the single panel), `ui/FoodPanelGuardTest.kt` (fails if a second one appears) |
| the footer's five doors are a menu | `ui/MenuScreen.kt`, `ui/Footer.kt` (item action row only) |
| one stepper, drawn, used by weight too | `ui/AmountEdit.kt`, `ui/WeightEntryScreen.kt` |
| type roles, never raw variants | `ui/Typography.kt`; `grep -rn LightTextVariant tool/src/main/kotlin | grep -v ui/Typography.kt` is empty |
| syncing is opt-in to a server you host | `ui/SettingsScreen.kt` (`SELF-HOSTED SYNC`), `docs/sync-protocol.md`, `docs/self-hosting.md` |
| any day you can turn to can be logged | `ui/DiaryAccordion.kt` (`addAllowed` is `date <= today`), `ui/QuickAddButton.kt` (the add flow carries the day on screen), `ui/AddScreen.kt` (the chooser names the day it writes) |
| a weigh-in reaches the server, including one logged before that was never sent | `data/DiaryRepository.kt` (`logWeight` writes the row and its mark in one transaction; `pendingBatch` backfills unmarked weigh-ins), `domain/Sync.kt` (`unmarkedWeights`, `orphanWeightRefs`), `domain/WeightLog.kt` |
| one way to weigh in: the settings row opens the same screen | `ui/SettingsScreen.kt` (the `WEIGHT` row pushes `Panel.WEIGHT`), `ui/WeightEntryScreen.kt` |
| an explicit sync asks the contract's 31 days, and a day the phone lacks says so | `domain/SyncWindow.kt`, `ui/DiaryScreen.kt` (`SYNC DAY`), `domain/AdoptedRow.kt` (an adopted web row stays editable) |
| the menu row reads `LOG`, because the same place logs weight | `ui/MenuScreen.kt` (`menuRows`), `ui/AddScreen.kt` (`WEIGH IN`) |