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
export const DELIVERY = { freeAbove: 1499, fee: 79, states: process.env.DELIVERY_STATES || 'Maharashtra' };
