import { SITE_URL, SHOP } from './site';

/** Shop details that must be real before the public sees the site. */
export function missingDetails() {
  const out = [];
  if (SHOP.name === 'MyShop') out.push('SHOP_NAME');
  for (const [key, val] of [['SHOP_EMAIL', SHOP.email], ['SHOP_PHONE', SHOP.phone], ['SHOP_ADDRESS', SHOP.address], ['GRIEVANCE_OFFICER', SHOP.officer]]) {
    if (!val || val.startsWith('[')) out.push(key);
  }
  return out;
}

/** True only on the real website with every detail filled in. Anything else (your laptop, a test server) is kept out of Google. */
export function isLive() {
  return !/localhost|127\.0\.0\.1|192\.168\.|\.local\b/.test(SITE_URL) && missingDetails().length === 0;
}
