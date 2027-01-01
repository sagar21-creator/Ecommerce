import { send } from './csrf';

/** Calls the admin API. Throws an Error with a plain message the page can show. */
export async function adm(method, url, body) {
  const res = method === 'GET' ? await fetch(url).catch(() => { throw new Error('Could not reach the server. Check your connection and try again.'); }) : await send(url, method, body);
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    const first = data.errors && Object.entries(data.errors)[0];
    const e = new Error(first ? `${first[0]}: ${first[1]}` : data.detail || 'Something went wrong. Please try again.');
    e.status = res.status;
    throw e;
  }
  return data;
}

export async function upload(file) {
  const token = decodeURIComponent(document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)?.[1] || '');
  const form = new FormData();
  form.append('file', file);
  const res = await fetch('/api/admin/uploads', { method: 'POST', headers: { 'X-XSRF-TOKEN': token }, body: form });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(data.detail || 'Upload failed. Use a JPG, PNG or WebP picture under 3 MB.');
  return data.url;
}

export const when = (iso) => new Date(iso).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' });

export const STATUS_LABEL = {
  PENDING_PAYMENT: 'Awaiting payment', PLACED: 'New', PACKED: 'Packed', SHIPPED: 'Shipped',
  READY_FOR_PICKUP: 'Ready for pickup', DELIVERED: 'Delivered', CANCELLED: 'Cancelled', RETURNED: 'Returned',
};
