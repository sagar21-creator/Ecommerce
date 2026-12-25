// Safe wrapper for browser storage. Storage can be blocked or full, so every call is guarded.
//
// What goes where (see README):
//   cookie          login session and cart id (HttpOnly, set by the server; scripts cannot read them)
//   sessionStorage  checkout draft and the order's duplicate-protection key (this tab only, gone when it closes)
//   localStorage    harmless preferences only, with an expiry. Never login data, tokens or addresses.
const PREFIX = 'shop:v1:';

function area(kind) {
  try { return kind === 'session' ? window.sessionStorage : window.localStorage; } catch { return null; }
}

export function read(kind, key, fallback = null) {
  const s = area(kind);
  if (!s) return fallback;
  try {
    const raw = s.getItem(PREFIX + key);
    if (!raw) return fallback;
    const { v, exp } = JSON.parse(raw);
    if (exp && exp < Date.now()) { s.removeItem(PREFIX + key); return fallback; }
    return v;
  } catch { return fallback; }
}

export function write(kind, key, value, ttlMs = 0) {
  const s = area(kind);
  if (!s) return;
  try { s.setItem(PREFIX + key, JSON.stringify({ v: value, exp: ttlMs ? Date.now() + ttlMs : 0 })); } catch {}
}

export function remove(kind, key) {
  try { area(kind)?.removeItem(PREFIX + key); } catch {}
}
