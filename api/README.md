# lightfare-api — the Fat Secret proxy

Fat Secret requires tokens to be minted from a proxy and every call to originate from a whitelisted address,
so the phone cannot call them itself and must not carry the client secret. This Worker is that proxy. It holds
the credentials, caches the token, forwards the three calls the app makes and caches the answers.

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

## Deploying

```bash
cd api
npx wrangler kv namespace create FATSECRET_CACHE     # paste the id into wrangler.toml
npx wrangler secret put FATSECRET_CLIENT_ID
npx wrangler secret put FATSECRET_CLIENT_SECRET
npx wrangler deploy
```

The client id and secret are the ones in `~/.config/lightfare/fatsecret.env`; they are never committed and
never returned in a response.

## The step that is not code

The Fat Secret console must accept calls from the Worker's egress. Workers have no fixed egress IP on
non-enterprise plans, so under **Manage API Keys → IP Restrictions** the key needs `0.0.0.0/0` and `::/0`
(Premier and Premier Free accept CIDR ranges; Fat Secret's own support recommends exactly these two for
callers without a static address). Without that step every call returns error 21, "Invalid IP address
detected", even with a valid token.

If a fixed IP is required later, the same Worker code runs unchanged on a $4–5/month VPS, and the whitelist
becomes that one address.

## Privacy

No request logging, no analytics, no identifiers: the Worker keeps only a count of the day's upstream calls so
it can degrade politely instead of being cut off. The app's disclosure line can therefore be honest — queries
leave the device, and nothing about the device leaves with them.
