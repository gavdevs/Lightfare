# Lightfare 0.2.0

The first version submitted to the Tool Library. Version code 2, version name 0.2.0, built against Light SDK 0.4.2.

## What it is

A food and nutrition diary for the Light Phone III, built to be opened, used and closed. No feed to scroll, no streaks to protect, no notification asking you back.

## What this version does

- **A day at a glance.** Home shows calories remaining, the three macros, and the share of the day each macro accounts for.
- **The diary.** Meals as accordions you drill into, one screen per entry with the portion, the nutrients and the source of the food. Any entry can be edited or deleted, and a day can be copied forward.
- **Water, weight, height.** Water in millilitres or fluid ounces, weight with a trend sparkline, height where a weight target or BMI needs it.
- **Fasting.** A timer with a chosen window, a chart of the current fast, scheduled local alerts for the fast ending, and a history of completed fasts.
- **The food database is on the phone.** A USDA FoodData Central catalogue ships inside the app, so searching, logging and editing work with no connection at all.
- **Barcodes**, read from the camera where an online lookup is enabled, and stored so a scan only happens once.
- **Your data leaves on your terms.** Settings exports every table to one versioned JSON file and imports it back, so the diary survives a reinstall or a new phone.

## What leaves the phone, and only if you ask

Online search is off in a fresh install. Settings carries a `FAT SECRET SEARCH` row with an explicit disclosure before it can be turned on, naming the three things a lookup sends — the words you search, a barcode you scan, and the id of a food you open — and the things that never leave: meals, weight, fasts, water, history. Turning it off again stops every request.

Fat Secret's terms require their token to be minted server-side, so lookups go through a small proxy instead of the app holding a credential. Its source is in `api/` in this repository; it has no request logging, stores no IP addresses and keeps no identifiers, and the APK contains neither a client id nor a client secret.

## No accounts, no analytics, no advertising

No sign-up, no telemetry, no third-party SDKs, no ads, no paywall. The release build declares only what the app actually does — internet and network state for opt-in lookups, camera for barcodes, wake and boot permissions so a fasting alert survives the night — and the dependency gate that ships with the SDK passes.

## Source and licence

MIT. The app, the proxy, the specs behind it and the decisions taken while building it are all in the same public repository, and the release APK is published as a GitHub release.

## Known limits

- Online search depends on Fat Secret staying reachable, and degrades to the bundled catalogue when it is not.
- There is no wearable or Health Connect sync in this version.
- Export is JSON, not CSV.
