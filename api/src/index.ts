/**
 * Lightfare's Fat Secret proxy.
 *
 * Fat Secret requires that OAuth tokens be minted from a proxy and that every API call originate from a
 * whitelisted address. This Worker is that proxy: it holds the client credentials, caches the token, and
 * forwards the three calls the app makes.
 *
 * Responses are passed through in Fat Secret's own JSON shape, so the app parses exactly what it parses
 * today and only its base URL changes.
 */

interface Env {
  FATSECRET_CACHE: KVNamespace;
  FATSECRET_CLIENT_ID: string;
  FATSECRET_CLIENT_SECRET: string;
  FATSECRET_SCOPE?: string;
  DAILY_CALL_CAP?: string;
}

const API = 'https://platform.fatsecret.com';
const TOKEN_URL = 'https://oauth.fatsecret.com/connect/token';
const TOKEN_KEY = 'token';
const CALLS_KEY = 'calls';

/** Cache lifetimes by endpoint, in seconds. */
const TTL = {
  search: 600,
  food: 7 * 24 * 3600,
  barcode: 30 * 24 * 3600,
} as const;

const J = { 'content-type': 'application/json' } as const;

function json(body: unknown, status = 200, extra: Record<string, string> = {}): Response {
  return new Response(JSON.stringify(body), { status, headers: { ...J, ...extra } });
}

function fail(reason: string, status: number, detail?: string): Response {
  return json({ error: reason, ...(detail ? { detail } : {}) }, status);
}

/** A token minted by this Worker and cached in KV until shortly before expiry. */
async function token(env: Env): Promise<string | null> {
  const cached = await env.FATSECRET_CACHE.get(TOKEN_KEY);
  if (cached) return cached;

  const body = new URLSearchParams({
    grant_type: 'client_credentials',
    scope: env.FATSECRET_SCOPE ?? 'premier barcode',
  });
  const basic = btoa(`${env.FATSECRET_CLIENT_ID}:${env.FATSECRET_CLIENT_SECRET}`);
  const res = await fetch(TOKEN_URL, {
    method: 'POST',
    headers: {
      authorization: `Basic ${basic}`,
      'content-type': 'application/x-www-form-urlencoded',
    },
    body,
  });
  if (!res.ok) return null;

  const parsed = (await res.json()) as { access_token?: string; expires_in?: number };
  if (!parsed.access_token) return null;

  // Fat Secret's tokens last hours; keep a margin so a call never races the expiry.
  const ttl = Math.max(60, (parsed.expires_in ?? 3600) - 300);
  await env.FATSECRET_CACHE.put(TOKEN_KEY, parsed.access_token, { expirationTtl: ttl });
  return parsed.access_token;
}

/** Calls Fat Secret, re-minting once if the token was rejected. */
async function call(env: Env, path: string, params: Record<string, string>): Promise<Response> {
  const url = new URL(path, API);
  for (const [k, v] of Object.entries(params)) url.searchParams.set(k, v);

  const once = async (bearer: string) =>
    fetch(url, { headers: { authorization: `Bearer ${bearer}`, accept: 'application/json' } });

  let bearer = await token(env);
  if (!bearer) return fail('not_configured', 503);

  let res = await once(bearer);
  if (res.status === 401) {
    await env.FATSECRET_CACHE.delete(TOKEN_KEY);
    bearer = await token(env);
    if (!bearer) return fail('not_configured', 503);
    res = await once(bearer);
  }
  return res;
}

/** The day's Fat Secret budget, so a busy day degrades politely instead of being cut off. */
async function underBudget(env: Env): Promise<boolean> {
  const cap = Number(env.DAILY_CALL_CAP ?? '4000');
  const day = new Date().toISOString().slice(0, 10);
  const key = `${CALLS_KEY}:${day}`;
  const used = Number((await env.FATSECRET_CACHE.get(key)) ?? '0');
  if (used >= cap) return false;
  await env.FATSECRET_CACHE.put(key, String(used + 1), { expirationTtl: 2 * 24 * 3600 });
  return true;
}

/** A tiny per-isolate rate limit: enough to stop a single client hammering the Worker. */
const seen = new Map<string, { count: number; reset: number }>();
function rateLimited(ip: string, perMinute = 30): boolean {
  const now = Date.now();
  const entry = seen.get(ip);
  if (!entry || now > entry.reset) {
    seen.set(ip, { count: 1, reset: now + 60_000 });
    return false;
  }
  entry.count += 1;
  return entry.count > perMinute;
}

async function cached(env: Env, key: string, ttl: number, produce: () => Promise<Response>): Promise<Response> {
  const hit = await env.FATSECRET_CACHE.get(key);
  if (hit) return new Response(hit, { headers: { ...J, 'x-lightfare-cache': 'hit' } });

  const res = await produce();
  const text = await res.text();
  if (res.ok) {
    await env.FATSECRET_CACHE.put(key, text, { expirationTtl: ttl });
  }
  return new Response(text, {
    status: res.status,
    headers: { ...J, 'x-lightfare-cache': 'miss' },
  });
}

function normalise(value: string | null): string {
  return (value ?? '').trim().toLowerCase().replace(/\s+/g, ' ');
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);
    if (request.method !== 'GET') return fail('method_not_allowed', 405);

    if (url.pathname === '/v1/health') {
      const ready = Boolean(env.FATSECRET_CLIENT_ID && env.FATSECRET_CLIENT_SECRET);
      return json({ ok: ready, scope: env.FATSECRET_SCOPE ?? 'premier barcode' }, ready ? 200 : 503);
    }

    const ip = request.headers.get('cf-connecting-ip') ?? 'unknown';
    if (rateLimited(ip)) return fail('rate_limited', 429);

    if (url.pathname === '/v1/search') {
      const q = normalise(url.searchParams.get('q'));
      if (q.length < 2) return fail('bad_request', 400, 'q needs at least two characters');
      const page = url.searchParams.get('page') ?? '0';
      if (!(await underBudget(env))) return fail('rate_limited', 429, 'daily budget');
      return cached(env, `s:${q}:${page}`, TTL.search, () =>
        call(env, '/rest/foods/search/v3', {
          search_expression: q,
          page_number: page,
          max_results: '20',
          format: 'json',
        }),
      );
    }

    if (url.pathname.startsWith('/v1/food/')) {
      const id = url.pathname.slice('/v1/food/'.length);
      if (!/^\d+$/.test(id)) return fail('bad_request', 400, 'food id is numeric');
      if (!(await underBudget(env))) return fail('rate_limited', 429, 'daily budget');
      return cached(env, `f:${id}`, TTL.food, () =>
        call(env, '/rest/food/v3', { food_id: id, format: 'json' }),
      );
    }

    if (url.pathname.startsWith('/v1/barcode/')) {
      const code = url.pathname.slice('/v1/barcode/'.length);
      if (!/^\d{6,14}$/.test(code)) return fail('bad_request', 400, 'barcode is 6-14 digits');
      if (!(await underBudget(env))) return fail('rate_limited', 429, 'daily budget');
      return cached(env, `b:${code}`, TTL.barcode, async () => {
        const found = await call(env, '/rest/food/barcode/find-by-id/v3', {
          barcode: code,
          format: 'json',
        });
        if (!found.ok) return found;
        const body = (await found.text()).trim();
        // Fat Secret reports an unknown code as an error object; turn it into a clear 404.
        if (body.startsWith('{') && body.includes('"error"')) return fail('unknown_barcode', 404);
        return new Response(body, { headers: J });
      });
    }

    return fail('not_found', 404);
  },
};
