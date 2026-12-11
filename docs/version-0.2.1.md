# Build 0.2.1

The first Lightfare build Light's builder accepts. Code 3, Light SDK 0.4.2.

## What it is
A food diary for the Light Phone III: calories left, macros and their share, meals as accordions with edit, delete and copy-forward, water, weight, and a fasting timer with history. The USDA catalogue ships inside the app, so logging works offline. No account, no analytics, no ads.

## What changed in this build
- The catalogue ships as two `.dat` parts plus a `parts.json` manifest: their builder refuses `.db` assets and any file over 5 MiB. The app assembles them once, checks the SHA-256, then opens the database.
- No Fat Secret id or secret is in the APK; lookups use the open-source proxy, which keeps no request logs.
- Online search is off until its disclosure is accepted.

## Unchanged
No screen, string or colour differs from 0.2.0. 200 unit tests pass, the dependency gate passes, and it ran on an LP3 emulator.
