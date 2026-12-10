# Design: Fat Secret search

## Transport, copied from the working implementation

HealthForge already has a tested Fat Secret client; this ports its shape instead of
rediscovering it:

- token: `POST https://oauth.fatsecret.com/connect/token`, HTTP Basic `client_id:client_secret`,
  form `grant_type=client_credentials&scope=premier barcode`; cache until ~5 minutes before
  expiry (24 h lifetime).
- search: `GET https://platform.fatsecret.com/rest/foods/search/v3?search_expression=…&format=json`.
- detail on selection: `food.get` — the search payload is not enough to log.
- barcode: `/rest/food/barcode/find-by-id/v3?barcode=<GTIN>` under the `premier` scope; a Basic
  key answers `error 14 Missing scope`, which must surface as "this key cannot scan" and not
  as a crash.

Requests carry `Authorization: Bearer <token>`. Timeouts: 5 s connect, 8 s read, no retries
beyond one for a 401 (re-mint the token once).

## Credentials

Read at build time from `~/.config/lightfare/fatsecret.env` (mode 600, outside the repo, listed
in `.gitignore`):

```
FATSECRET_CLIENT_ID=...
FATSECRET_CLIENT_SECRET=...
```

Gradle exposes them through `buildConfigField`; nothing is committed. **The APK therefore
contains the secret**, which is acceptable for the owner's personal build and unacceptable for
a public release — the release path must move to a proxy before the toolbox submission.

## What the phone can and cannot do

Fat Secret authorises by **source IP**, not by the user. On the owner's home network the phone
egresses through the whitelisted IP and works. On cellular or a foreign Wi-Fi the request is
rejected — the app must degrade to the bundled catalogue with a one-line notice, never a dead
screen. This is the accepted cost of "no proxy yet"; the proxy on Isengard removes it later.

## Mapping into the app's model

`servings.serving[]` → a serving list with `metricAmount` (grams) preferred; when a serving
reports only `measurementDescription` ("Per 1/2 cup") the grams come from
`metricServingAmount` if present, otherwise the serving is offered as name-only and the user
picks grams. Every nutrient maps to one of the app's 18 fields; anything Fat Secret omits stays
**null**, never zero. `netCarbs` is derived from carbohydrate − fibre, never taken from the
service.

## Caching

A fetched food is written to a `remote_foods` table keyed by Fat Secret `food_id`, with its
per-100 g nutrients and serving list. Entries reference it the same way they reference a
bundled food, so a logged meal renders with no network. Cache rows are replaced on re-fetch;
there is no expiry sweep in this change.

## Credit

`POWERED BY FAT SECRET` renders on the add screen whenever the visible results came from Fat
Secret, and on a food detail whose numbers came from Fat Secret. Bundled results keep the USDA
credit. One provider constant per row's provenance, decided at render time from the food's own
source field — so mixed result lists stay honest.

## Result order

Bundled matches come first. The bundled search requires every query token as a word prefix, so
its rows are the precise answers — and the only ones carrying household portions — while Fat
Secret's fuzzy hits follow. The list stays a single scroll: each row names its own source, so a
mixed list credits every row without section headers.

## Offline and failure states

| condition | behaviour |
|---|---|
| no credentials | bundled search only, no credit change |
| network down / timeout | bundled results plus `OFFLINE · BUNDLED FOODS` |
| 401 after re-mint | bundled results plus `FAT SECRET SIGN-IN FAILED` |
| IP not whitelisted | bundled results plus `FAT SECRET UNAVAILABLE ON THIS NETWORK` |
| empty result set | `NO MATCHES` with the bundled fallback offered |

## Tests

- Token cache: minted once, refreshed on 401, not re-minted per keystroke.
- Serving selection: gram maths for a metric serving and for a cup-based serving.
- Mapping: a payload with `vitamin_d` absent produces null, not 0; fibre/sugar subtraction
  matches the app's net-carb rule.
- Failure matrix above, each with its exact user-visible string.
