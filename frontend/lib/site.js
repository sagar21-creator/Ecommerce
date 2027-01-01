// Public details of the shop. Set these as environment variables when you deploy (see README).
export const SITE_URL = (process.env.SITE_URL || 'http://localhost:3000').replace(/\/$/, '');
export const SHOP = {
  name: process.env.SHOP_NAME || 'MyShop',
  email: process.env.SHOP_EMAIL || '[add your shop email]',
  phone: process.env.SHOP_PHONE || '[add your shop phone]',
  address: process.env.SHOP_ADDRESS || '[add your shop address]',
  whatsapp: (process.env.WHATSAPP_NUMBER || '').replace(/\D/g, ''), // digits with country code, e.g. 917558369158
  officer: process.env.GRIEVANCE_OFFICER || '[add the name of your grievance officer]',
};
// Keep in step with shop.free-shipping-above and shop.shipping-fee in application.yml until these move to admin settings.
import { api } from './api';

const STATES = process.env.DELIVERY_STATES || 'Maharashtra';
export const DELIVERY = { freeAbove: 1499, fee: 79, cod: true, codMinPct: 30, codMax: 5000, cancelHours: 24, cancelPct: 0, cancelMin: 0, states: STATES, stateList: STATES.split(',').map((x) => x.trim()).filter(Boolean) };

/** Live delivery rules from the shop settings (admin). Falls back to the env constants if the backend is unreachable. */
export async function getDelivery() {
  try {
    const d = await api('/api/shop');
    if (d) return { freeAbove: Number(d.freeShippingAbove), fee: Number(d.shippingFee), stateList: d.allowedStates, states: d.allowedStates.length ? d.allowedStates.join(', ') : 'all states', cod: d.codEnabled, codMinPct: d.codMinPrepaidPercent, codMax: Number(d.codMaxOrder), cancelHours: d.cancelWindowHours, cancelPct: Number(d.cancelFeePercent), cancelMin: Number(d.cancelFeeMin) };
  } catch { /* use the defaults */ }
  return DELIVERY;
}
