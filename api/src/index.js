/**
 * Lightfare's Fat Secret proxy.
 *
 * Fat Secret's terms require tokens to be minted from a proxy and calls to come from an approved address,
 * so the phone must not carry the client secret. This Worker is that proxy: it holds the credentials,
 * caches the token, forwards the three calls the app makes and caches the answers.
 *
 * Responses are Fat Secret's own JSON, unchanged, so the app only changes its base URL.
 *
 * Plain JavaScript on purpose: this file is the deployed artifact, with no build step between the
 * repository and what runs at the edge.
 */

const API = 'https://platform.fatsecret.com';
const TOKEN_URL = 'https://oauth.fatsecret.com/connect/token';
const TOKEN_KEY = 'token';
const CALLS_KEY = 'calls';

const TTL_SEARCH = 600;
const TTL_FOOD = 604800;
const TTL_BARCODE = 2592000;
const JSON_HEADERS = { 'content-type': 'application/json' };

function reply(body, status, headers) {
  return new Response(JSON.stringify(body), {
    status: status || 200,
    headers: Object.assign({}, JSON_HEADERS, headers || {}),
  });
}

function fail(reason, status, detail) {
  const body = { error: reason };
  if (detail) body.detail = detail;
  return reply(body, status);
}

/** A token minted by this Worker and cached in KV until shortly before it expires. */
async function token(env) {
  const cached = await env.FATSECRET_CACHE.get(TOKEN_KEY);
  if (cached) return cached;

  const form = new URLSearchParams({
    grant_type: 'client_credentials',
    scope: env.FATSECRET_SCOPE || 'premier barcode',
  });
  const basic = btoa(env.FATSECRET_CLIENT_ID + ':' + env.FATSECRET_CLIENT_SECRET);
  const res = await fetch(TOKEN_URL, {
    method: 'POST',
    headers: {
      authorization: 'Basic ' + basic,
      'content-type': 'application/x-www-form-urlencoded',
    },
    body: form,
  });
  if (!res.ok) return null;

  const parsed = await res.json();
  if (!parsed.access_token) return null;

  const lifetime = parsed.expires_in || 3600;
  const ttl = Math.max(60, lifetime - 300);
  await env.FATSECRET_CACHE.put(TOKEN_KEY, parsed.access_token, { expirationTtl: ttl });
  return parsed.access_token;
}

/** Calls Fat Secret, re-minting once if the cached token was rejected. */
async function call(env, path, params) {
  const url = new URL(path, API);
  Object.keys(params).forEach(function (key) {
    url.searchParams.set(key, params[key]);
  });

  async function once(bearer) {
    return fetch(url.toString(), {
      headers: { authorization: 'Bearer ' + bearer, accept: 'application/json' },
    });
  }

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

/** The day's upstream budget, so a busy day degrades politely instead of being cut off. */
async function underBudget(env) {
  const cap = Number(env.DAILY_CALL_CAP || '4000');
  const day = new Date().toISOString().slice(0, 10);
  const key = CALLS_KEY + ':' + day;
  const used = Number((await env.FATSECRET_CACHE.get(key)) || '0');
  if (used >= cap) return false;
  await env.FATSECRET_CACHE.put(key, String(used + 1), { expirationTtl: 172800 });
  return true;
}

/** A per-isolate rate limit: enough to stop one client hammering the Worker. */
const seen = new Map();
function rateLimited(ip, perMinute) {
  const now = Date.now();
  const entry = seen.get(ip);
  if (!entry || now > entry.reset) {
    seen.set(ip, { count: 1, reset: now + 60000 });
    return false;
  }
  entry.count += 1;
  return entry.count > (perMinute || 30);
}

/**
 * Serves from cache, or calls the provider and caches the result — but never caches a provider error.
 * Fat Secret reports failures as HTTP 200 with an `error` object, so the body has to be inspected:
 * an error must reach the caller as a failure, and must not sit in the cache for days.
 */
async function cached(env, key, ttl, produce) {
  const hit = await env.FATSECRET_CACHE.get(key);
  if (hit) {
    return new Response(hit, { headers: Object.assign({}, JSON_HEADERS, { 'x-lightfare-cache': 'hit' }) });
  }

  const res = await produce();
  const text = await res.text();

  if (!res.ok) {
    return new Response(text, {
      status: res.status,
      headers: Object.assign({}, JSON_HEADERS, { 'x-lightfare-cache': 'miss' }),
    });
  }

  let upstream = null;
  try {
    const parsed = JSON.parse(text);
    if (parsed && parsed.error) upstream = parsed.error;
  } catch (ignored) {
    upstream = { code: 'unparsed', message: 'provider returned a body that is not JSON' };
  }

  if (upstream) {
    // 21 is Fat Secret's "this address is not allowed" — a deployment problem, not a user's typo.
    if (Number(upstream.code) === 21) {
      return fail('upstream_ip_rejected', 503, String(upstream.message || 'provider rejected this address'));
    }
    if (Number(upstream.code) === 211) return fail('unknown_barcode', 404);
    return fail('upstream_error', 502, String(upstream.code || '') + ' ' + String(upstream.message || ''));
  }

  await env.FATSECRET_CACHE.put(key, text, { expirationTtl: ttl });
  return new Response(text, {
    headers: Object.assign({}, JSON_HEADERS, { 'x-lightfare-cache': 'miss' }),
  });
}

function normalise(value) {
  return (value || '').trim().toLowerCase().replace(/\s+/g, ' ');
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    if (url.pathname === '/v1/health') {
      const ready = Boolean(env.FATSECRET_CLIENT_ID && env.FATSECRET_CLIENT_SECRET);
      return reply({ ok: ready, scope: env.FATSECRET_SCOPE || 'premier barcode' }, ready ? 200 : 503);
    }

    if (request.method !== 'GET') return fail('method_not_allowed', 405);

    const ip = request.headers.get('cf-connecting-ip') || 'unknown';
    if (rateLimited(ip)) return fail('rate_limited', 429);

    if (url.pathname === '/v1/search') {
      const q = normalise(url.searchParams.get('q'));
      if (q.length < 2) return fail('bad_request', 400, 'q needs at least two characters');
      const page = url.searchParams.get('page') || '0';
      if (!(await underBudget(env))) return fail('rate_limited', 429, 'daily budget');
      return cached(env, 's:' + q + ':' + page, TTL_SEARCH, function () {
        return call(env, '/rest/foods/search/v3', {
          search_expression: q,
          page_number: page,
          max_results: '20',
          format: 'json',
        });
      });
    }

    if (url.pathname.indexOf('/v1/food/') === 0) {
      const id = url.pathname.slice('/v1/food/'.length);
      if (!/^\d+$/.test(id)) return fail('bad_request', 400, 'food id is numeric');
      if (!(await underBudget(env))) return fail('rate_limited', 429, 'daily budget');
      return cached(env, 'f:' + id, TTL_FOOD, function () {
        return call(env, '/rest/food/v3', { food_id: id, format: 'json' });
      });
    }

    if (url.pathname.indexOf('/v1/barcode/') === 0) {
      const code = url.pathname.slice('/v1/barcode/'.length);
      if (!/^\d{6,14}$/.test(code)) return fail('bad_request', 400, 'barcode is 6-14 digits');
      if (!(await underBudget(env))) return fail('rate_limited', 429, 'daily budget');
      return cached(env, 'b:' + code, TTL_BARCODE, function () {
        return call(env, '/rest/food/barcode/find-by-id/v3', { barcode: code, format: 'json' });
      });
    }

    return fail('not_found', 404);
  },
};
