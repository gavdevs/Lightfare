# Lightfare 0.2.1

Version code 3, built against Light SDK 0.4.2. A food diary for the Light Phone III: open it, log, close it.

## What it does
- calories remaining, macros, each one's share
- meals as drill-down accordions; edit, delete, or copy a past day or meal forward
- water, weight, height, and a fasting timer with alerts and history
- a USDA catalogue on the phone, so a day works with no connection
- barcodes, scanned once and remembered
- everything exports to one JSON file, and imports back

## What leaves the phone
Online search is off until turned on, and the disclosure names the three things a lookup sends — search words, a barcode, a food id — and what never leaves: meals, weight, fasts, water, history. The proxy holding the API token is open source in api/, and keeps no request logs, no stored IPs, no identifiers.

## Nothing else
No account, no analytics, no ads. MIT, one public repo.
