const BASE = process.env.API_URL || 'http://localhost:8080';

export async function api(path) {
  const res = await fetch(BASE + path, { cache: 'no-store', signal: AbortSignal.timeout(8000) });
  if (res.status === 404) return null;
  if (!res.ok) throw new Error(`API ${res.status}`);
  return res.json();
}

export const rupees = (n) => '₹' + Number(n).toLocaleString('en-IN');
