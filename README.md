# Lightfare

A nutrition diary for the Light Phone III — calories, macros, micros, meals, water and fasting,
built as an official Light SDK tool.

**Local-first by design.** The food database ships inside the app (USDA FoodData Central SR Legacy,
public domain). No account, no key, no server, no analytics, and no network calls in v1. That is not
a limitation — it is what lets the app hold a real diary without shipping a credential that FatSecret
forbids a device from holding.

Status: MVP in build. Personal testing build first; Tool Library submission is a later change.

- Spec: `openspec/changes/add-lightfare-mvp/`
- SDK: forked from [lightphone/light-sdk](https://github.com/lightphone/light-sdk) v0.4.2; `sdk/`,
  `plugin/`, `lint-rules/` and `builder/` are untouched upstream code, the product lives in `tool/`.
- Units are stored in grams and millilitres and converted only at display, so switching metric and
  imperial never rewrites a record.
