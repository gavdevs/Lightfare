# fatsecret-opt-in

## Why

The Tool Library asks for tools that "favor local interaction over internet connectivity" and for "clear
disclosure of any data that leaves the device". Today the app decides for the owner: if the build has
credentials, every search silently leaves the phone.

The owner's decision (2026-12-10): *"in settings, a setting to use the Fat Secret API or not, and maybe a
little disclaimer: data will leave your device, but it's only for searching food … let them know exactly
what's leaving their device, what it's used for, and make it an opt-in feature."*

So the network becomes a choice the owner makes in Settings, off on a fresh install, and turning it on
shows exactly what will leave and why. The distributed build stops carrying credentials at all and talks
to the proxy in `api/`.

## What changes

- **A Settings row, `FAT SECRET SEARCH`, off by default.** Off means the app issues no request of any
  kind: search reads the bundled catalogue, and barcode says so instead of trying.
- **A disclosure panel on the way to `ON`.** It names the three things that leave the phone — search text,
  barcode, food id — states what they are used for, and states what never leaves: meals, weight, fasts,
  water, history. Turning it on is a deliberate second press, not a consequence of typing.
- **The gate lives in one place.** `RemoteFoodSearch` refuses to call out unless the setting is on, so no
  screen can bypass it, and cache hits still resolve logged foods without a connection.
- **The distributed build carries no credentials.** `LIGHTFARE_API_URL` points at the proxy; the client id
  and secret exist only as Worker secrets. The personal build may still inject credentials directly.
- **Attribution is unchanged.** `POWERED BY FAT SECRET` appears on any row that came from Fat Secret, and
  the bundle's own credit stays on bundled rows.
