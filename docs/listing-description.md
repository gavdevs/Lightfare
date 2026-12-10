# Lightfare

A nutrition diary for the Light Phone III. Open it, log what you ate, close it.

## The day
- calories left, macros, and each one's share
- meals as drill-down accordions; edit or delete any entry
- water, weight, an optional fasting timer with history

## On the phone
A full USDA catalogue ships in the app and the diary is local, so a day can be read or edited with no connection. Rows say where they came from: USDA FoodData Central, or Powered by Fat Secret.

## Online search is opt-in
A fresh install makes no request. `Fat Secret Search` sits in Settings, off by default; turning it on names what leaves the phone — search words, a barcode, a food id — and says meals, weight, fasts and history never do.

## No accounts, analytics or ads
Fat Secret's token is minted server-side by the open-source proxy in `api/`, so the APK holds no credential. The proxy keeps no request logs, no stored IPs, no identifiers. MIT, Light SDK.
