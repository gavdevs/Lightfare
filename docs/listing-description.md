# Lightfare 0.2.1

A nutrition diary for the Light Phone III. Log a meal in a few taps, then put the phone down.

## The day
- calories left, macros, and each one's share
- meals as accordions, every entry editable or deletable, past days copy forward
- water, weight, and a fasting timer with its history

## Offline by default
A USDA catalogue ships inside the app, so searching and logging work with the signal off. Nothing is fetched to read your diary.

## Online search, if you want it
Off until you turn it on. The disclosure names the three things a lookup sends — your words, a barcode, a food id — and what stays: meals, weight, fasts, water, history. The proxy holding the Fat Secret token is open source in `api/` and writes no request logs.

## Nothing else
No account, no analytics, no ads. MIT, one public repo.
