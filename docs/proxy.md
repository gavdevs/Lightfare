# The Fat Secret proxy — why it exists and where it runs

Written before any code, because this decision gates the Tool Library submission and shapes the app's
network layer. Nothing here is built yet.

## Why the app cannot talk to Fat Secret directly

Three independent reasons, any one of which is enough:

1. **Fat Secret requires it.** Their OAuth 2.0 guide: *"fatsecret requires that OAuth 2.0 tokens be requested
   through a proxy server… tokens can only be requested from a finite number of IP addresses that you will be
   able to specify when managing your keys"*. Premier and Premier Free allow **CIDR ranges**, up to 15.
2. **The restriction covers every call, not just the token.** A valid token from an unlisted address still
   fails with error 21, "Invalid IP address detected". So every search, detail and barcode call must leave
   from a whitelisted IP.
3. **The APK cannot carry the credentials.** Today `FatSecretClient` mints a `client_credentials` token on the
   device from a key injected at build time. For a personal build on the home network that works; for a public
   tool it ships the owner's client id and secret inside a downloadable APK, and on cellular the phone's IP is
   not whitelisted anyway.

The Tool Library guidelines make the same demand twice: no secrets or tracking, and *"clear disclosure of any
data that leaves the device"*. A proxy with no credentials on the phone is the only shape that satisfies them.

## What the app sees

One base URL, baked in at build time, HTTPS only:

| endpoint | purpose | Fat Secret call | cache |
|---|---|---|---|
| `GET /v1/search?q=&page=&language=` | food search | `foods.search.v3` | 10 minutes per normalised query |
| `GET /v1/food/{id}` | detail with portions | `food.v3` | 7 days |
| `GET /v1/barcode/{code}` | barcode lookup | `food.find_id_for_barcode.v3` + `food.v3` | 30 days |
| `GET /v1/health` | build check | — | none |

No authentication from the device, no token, no account. A build with no base URL configured stays
bundled-only, exactly as it behaves today without credentials.

Responses are trimmed to what the app renders — id, name, brand, description, one line of macros, portions,
and the nutrient block — so a search result is a few kilobytes rather than Fat Secret's full envelope. Each
response carries its source so the app can print `POWERED BY FAT SECRET` on the rows it belongs to.

## What the server does

- Mints a `client_credentials` token with the `premier barcode` scope and caches it until shortly before
  expiry; retries once on a 401 by re-minting.
- Holds the client id and secret in the environment, never in a repository, never returned in a response.
- Caches per the table above in SQLite, so repeated searches for "coffee" cost nothing and barcode lookups
  survive an outage of theirs.
- Rate-limits per source IP (token bucket, ~30 requests/minute) and caps the day's Fat Secret calls, refusing
  politely rather than being cut off mid-month.
- Logs nothing per request: no IPs, no queries, no identifiers — counters only. The privacy line in the app
  can then be honest.
- Returns a specific, machine-readable reason on every failure (`offline`, `rate_limited`, `not_configured`,
  `unknown_barcode`, `upstream_error`) so the app's existing notice machinery keeps working.

## Where it runs

The requirement is a **fixed egress IP**, which rules most serverless platforms out — Cloudflare Workers have
no static egress on non-enterprise plans, and Vercel's functions do not either.

- **Recommended: a small VPS with a static IP** (Hetzner CX22 class, ~€4–5/month), the proxy in Node/Hono
  behind Cloudflare DNS, its one public IP whitelisted in the Fat Secret console. Boring, cheap, and the IP
  never changes. This is also what Fat Secret's own forum guidance suggests: *"run a small backend or proxy
  with a fixed IP (a cheap cloud VM is plenty)"*.
- **Workable but worse: a Cloudflare Worker plus a fixed-egress add-on** (Fixie or equivalent). Keeps the
  Cloudflare deployment story but adds a paid third-party hop in front of every call and a second thing to
  fail.
- **Rejected for the marketplace: Isengard with a Cloudflare Tunnel.** It works for the owner's own build and
  is fine for personal use, but a public tool that depends on one home server, one residential IP and one
  ISP's uptime is not something Light should accept, and a residential CIDR is too broad to leave whitelisted
  on a production key.

## What the Tool Library review will ask

- **Open source:** the repository is the fork of the public `lightphone/light-sdk` and stays public.
- **No analytics:** counters on the server, nothing per user, nothing per device.
- **Disclosure:** one line in the tool's description and one in the search screen: queries leave the device
  to Fat Secret through this proxy.
- **Attribution:** `POWERED BY FAT SECRET` on Fat Secret rows. White-label use is a paid tier we are not on.
- **Resilience:** a stranger's diary reads and writes entirely offline; only search degrades.
- **Legal:** Fat Secret's terms govern redistribution of their data and their branding. This is the one place
  a reviewer could reasonably say no, and no amount of engineering removes it — only a written answer from
  Fat Secret about a free, open-source tool would.

## Cost

A VPS at ~€5/month, plus whatever his Fat Secret account's Premier plan costs (visible in the console; the
plan is already in place because tokens with the `premier barcode` scope are being minted today). Call volume
is small: a heavy day is maybe 20 searches, 10 barcode scans and 30 detail fetches, and the cache removes most
of the repeats.

## What the owner has to do that I cannot

1. Decide the hostname (`api.lightfare.app`, or a subdomain of `loosewire.dev`).
2. Rent the VPS, or say which existing box has a static IP.
3. Add the proxy's IP to the Fat Secret console under IP Restrictions — a login only he can make.
4. Say yes to the legal question: submit as a free, open-source tool and see whether Light accepts Fat
   Secret-derived data.

## The cheapest ways to do it

The expensive part of the design above is not Fat Secret — it is the *fixed IP*. There are four ways to
avoid paying for one, cheapest first.

| option | monthly | what it costs you |
|---|---|---|
| **No proxy: Open Food Facts straight from the phone** (marketplace build) | $0 | No key, no IP rules, ODbL data with attribution; crowd-sourced quality, and their limits are 10 searches/min and 15 product reads/min **per user** when the calls come from the device itself. Requires an honest `User-Agent` with a contact address. |
| **Cloudflare Worker, free plan** + Fat Secret with `0.0.0.0/0` and `::/0` allow-listed | $0 | Fat Secret's own support recommends exactly those two ranges when the caller has no fixed IP. 100,000 requests/day free on Workers; KV cache free at this volume. The key sits server-side but the IP restriction no longer limits blast radius if it leaks. |
| **Oracle Cloud Always Free VM** (Ampere, static public IPv4) + Fat Secret with that one IP | $0 | A real fixed IP, so the key keeps its restriction. Costs ops: provisioning, TLS, patching; Oracle reclaims idle instances. |
| **Hetzner CX22-class VPS** + one allow-listed IP | €4–5 | The boring, reliable version of the row above. |

Separately from hosting, the data plan is the only unavoidable cost: Fat Secret Basic is free (5,000
calls/day, US data set, attribution, no barcode); **Premier Free** adds barcode and applies to startups under
$1M, non-profits and students; Premier paid otherwise. Barcode without Premier is not available.

### Recommendation

Split by build, which is the split the app already has:

- **Marketplace build → Open Food Facts, called from the phone.** No proxy to run, no key to leak, no IP
  question, nothing for Light's reviewers to distrust, and no Fat Secret terms to argue about. Barcode is its
  strongest feature (EAN/UPC primary key), and the bundled USDA catalogue still covers the gap when a product
  is unknown or the phone is offline.
- **Personal/agent build → Fat Secret, through a Cloudflare Worker on the free plan** with the two ranges
  allow-listed, or on the Oracle free VM if you would rather keep a tight IP restriction.

That gives the owner the accuracy he wants where it is his own key, and gives the public tool a source it can
legally and practically depend on for nothing.
