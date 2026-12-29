'use client';
import { useEffect, useState } from 'react';

const KEY = 'wishlist';
const EVT = 'wishlist-changed';

export function readList(key = KEY) {
  try { const v = JSON.parse(localStorage.getItem(key) || '[]'); return Array.isArray(v) ? v.filter((x) => typeof x === 'string') : []; } catch { return []; }
}
function write(key, list) {
  try { localStorage.setItem(key, JSON.stringify(list)); } catch { /* private window: it just will not be remembered */ }
  window.dispatchEvent(new Event(EVT));
}

/** Saved handles, kept in this browser only. Works without an account. */
export function useWishlist() {
  const [list, setList] = useState([]);
  useEffect(() => {
    const sync = () => setList(readList());
    sync();
    window.addEventListener(EVT, sync);
    window.addEventListener('storage', sync);
    return () => { window.removeEventListener(EVT, sync); window.removeEventListener('storage', sync); };
  }, []);
  const toggle = (handle) => { const cur = readList(); write(KEY, cur.includes(handle) ? cur.filter((h) => h !== handle) : [handle, ...cur].slice(0, 100)); };
  return { list, has: (h) => list.includes(h), toggle };
}

/** Remember the last few products the visitor looked at. */
export function remember(handle) {
  const cur = readList('recent').filter((h) => h !== handle);
  write('recent', [handle, ...cur].slice(0, 12));
}
