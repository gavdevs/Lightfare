# lightfare-api — the Fat Secret proxy

Fat Secret's terms say tokens must be minted from a proxy and calls must come from an approved address, so the
phone cannot call them itself and must not carry the client secret. This Worker is that proxy: it holds the
credentials, caches the token, forwards the three calls the app makes and caches the answers.

Responses are Fat Secret's own JSON, unchanged, so the app only changes its base URL.

## Endpoints

| request | upstream | cache |
|---|---|---|
| `GET /v1/search?q=&page=` | `foods.search.v3` | 10 min |
| `GET /v1/food/{id}` | `food.v3` | 7 days |
| `GET /v1/barcode/{code}` | `food.barcode.find-by-id.v3` | 30 days |
| `GET /v1/health` | — | — |

Errors are machine-readable: `not_configured`, `rate_limited`, `unknown_barcode`, `bad_request`,
`not_found`. The app maps these onto the notices it already draws.

## Status

Built and verified against the live API on 2026-12-10: search, food, barcode, unknown barcode, validation,
method guard and cache hits all behave as tabulated above. It type-checks clean and bundles to ~3.5 KB.

## IP restrictions

Fat Secret's console has an IP-restriction field, and their docs describe error 21, "Invalid IP address
detected", for callers outside it. **Measured, not assumed:** with the current key, a token mint and a search
issued straight from this PC on 2026-12-10 both returned 200 (scope `barcode premier`, token lifetime 24 h), so
the key is not currently restricting source addresses and a Worker's egress needs no allow-listing while that
holds.

Re-check at deploy time. If a call returns error 21, the key has gained a restriction and the Worker's egress
must be allowed: Premier and Premier Free accept CIDR ranges, and Fat Secret support's guidance for callers
without a static address is `0.0.0.0/0` plus `::/0`. Only a deliberately tight restriction needs a fixed
address, and then this same code runs unchanged on a $4–5/month VPS with that one IP allowed.

## Deploying

Either channel works; the API path needs no local wrangler login.

```bash
cd api
npx wrangler kv namespace create FATSECRET_CACHE     # paste the id into wrangler.toml
npx wrangler secret put FATSECRET_CLIENT_ID
npx wrangler secret put FATSECRET_CLIENT_SECRET
npx wrangler deploy
```

```text
# or over the Cloudflare API directly
PUT  /accounts/{account}/workers/scripts/lightfare-api            ES module body, metadata with main_module
PUT  /accounts/{account}/workers/scripts/lightfare-api/secrets    secret_text for the id and the secret
POST /accounts/{account}/workers/scripts/lightfare-api/subdomain  {"enabled": true}
```

The client id and secret are the ones in `~/.config/lightfare/fatsecret.env`; they live in the Worker as
secrets, are never committed, and are never returned in a response.

## Privacy

No request logging, no analytics, no identifiers: the Worker keeps only a count of the day's upstream calls so
it can degrade politely instead of being cut off. The app's disclosure line can therefore be honest — queries
leave the device, and nothing about the device leaves with them.
