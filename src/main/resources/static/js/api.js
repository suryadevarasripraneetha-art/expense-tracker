// Talking to the backend API.
//
// Tokens:
//  - The ACCESS token (JWT, 15 min) is kept in sessionStorage: per tab, survives page
//    navigation, gone when the tab closes. It is sent as "Authorization: Bearer ...".
//  - The REFRESH token lives in an HttpOnly cookie that JavaScript can't read at all.
//    When the access token is missing/expired we call /api/auth/refresh and the
//    browser attaches the cookie automatically.

const TOKEN_KEY = 'et.accessToken';
const EXPIRES_KEY = 'et.accessTokenExpires';

export class ApiError extends Error {
  constructor(status, body) {
    super((body && (body.detail || body.title)) || `Request failed (${status})`);
    this.status = status;
    this.errors = (body && body.errors) || {};
  }
}

export function saveSession(auth) {
  sessionStorage.setItem(TOKEN_KEY, auth.accessToken);
  // Treat the token as expired 30 s early, so it never runs out mid-request.
  sessionStorage.setItem(EXPIRES_KEY, String(Date.now() + (auth.expiresIn - 30) * 1000));
}

export function clearSession() {
  sessionStorage.removeItem(TOKEN_KEY);
  sessionStorage.removeItem(EXPIRES_KEY);
}

function validToken() {
  const token = sessionStorage.getItem(TOKEN_KEY);
  const expires = Number(sessionStorage.getItem(EXPIRES_KEY) || 0);
  return token && Date.now() < expires ? token : null;
}

// Several requests may notice an expired token at once; they all wait for ONE refresh call.
let refreshing = null;
export function refreshSession() {
  if (!refreshing) {
    refreshing = fetch('/api/auth/refresh', { method: 'POST' })
      .then(async (res) => {
        if (!res.ok) throw new ApiError(res.status, await readBody(res));
        const auth = await res.json();
        saveSession(auth);
        return auth;
      })
      .finally(() => { refreshing = null; });
  }
  return refreshing;
}

async function readBody(res) {
  const type = res.headers.get('content-type') || '';
  if (res.status === 204) return null;
  return type.includes('json') ? res.json() : res.text();
}

/** Only same-site paths are allowed as "next" after login (prevents open redirects to other sites). */
export function safeNext(next) {
  return typeof next === 'string' && next.startsWith('/') && !next.startsWith('//') && !next.startsWith('/\\')
    ? next : '/dashboard.html';
}

export function goToLogin() {
  clearSession();
  const next = location.pathname + location.search;
  location.href = '/login.html?next=' + encodeURIComponent(next);
}

/**
 * fetch() wrapper: JSON in/out, adds the access token, refreshes it once on 401,
 * throws ApiError with the server's "detail" message and field errors.
 */
export async function api(path, { method = 'GET', body, auth = true, raw = false } = {}) {
  const headers = {};
  if (body !== undefined) headers['Content-Type'] = 'application/json';

  const send = (token) => fetch(path, {
    method,
    headers: token ? { ...headers, Authorization: `Bearer ${token}` } : headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });

  let token = null;
  if (auth) {
    token = validToken();
    if (!token) {
      try { token = (await refreshSession()).accessToken; } catch { goToLogin(); throw new ApiError(401, null); }
    }
  }
  let res = await send(token);
  if (res.status === 401 && auth) {
    try { token = (await refreshSession()).accessToken; } catch { goToLogin(); throw new ApiError(401, null); }
    res = await send(token);
  }
  if (raw) return res;
  const data = await readBody(res);
  if (!res.ok) throw new ApiError(res.status, data);
  return data;
}

/** Turns {page:0, size:20, from:'', q:'x'} into "?page=0&size=20&q=x" (empty values skipped). */
export function query(params) {
  const q = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') q.append(k, v); });
  const s = q.toString();
  return s ? `?${s}` : '';
}
