# Build 0.2.2

The first Lightfare build Light's builder can compile. Code 4, Light SDK 0.4.2.

## What it is
A food diary for the Light Phone III: calories left, macros, meals as accordions with edit and copy-forward, water, weight, and a fasting timer with history. The USDA catalogue ships in the app, so logging works offline. No account, no analytics, no ads.

## What changed
- The catalogue ships as two `.dat` parts plus a `parts.json` manifest: their builder refuses `.db` assets and files over 5 MiB. The app joins them once, checks the SHA-256, then opens the database.
- The SDK is untouched v0.4.2; the barless scroll container lives in the tool's own code, since their builder supplies its own SDK.
- No Fat Secret id or secret is in the APK; lookups use the open-source proxy, which keeps no request logs. Online search stays off until its disclosure is accepted.

No screen, string or colour differs from 0.2.0. 200 tests pass; the release builds with their exact command and flags.
