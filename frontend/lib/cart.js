import { send } from './csrf';

async function call(url, method, body) {
  const res = await send(url, method, body);
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(data.detail || 'Something went wrong. Please try again.');
  window.dispatchEvent(new CustomEvent('cart:changed', { detail: data }));
  return data;
}

export const addItem = (variantId, quantity = 1) => call('/api/cart/items', 'POST', { variantId, quantity });
export const setQuantity = (variantId, quantity) => call(`/api/cart/items/${variantId}`, 'PUT', { quantity });
export const removeItem = (variantId) => call(`/api/cart/items/${variantId}`, 'DELETE');
export const applyCoupon = (code) => call('/api/cart/coupon', 'POST', { code });
export const removeCoupon = () => call('/api/cart/coupon', 'DELETE');
