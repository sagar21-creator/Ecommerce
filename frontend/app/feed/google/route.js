import { SITE_URL, SHOP } from '../../../lib/site';
import { api } from '../../../lib/api';
import { allProducts } from '../../../lib/catalog';

export const dynamic = 'force-dynamic';

const x = (s) => String(s ?? '').replace(/[<>&"']/g, (c) => ({ '<': '&lt;', '>': '&gt;', '&': '&amp;', '"': '&quot;', "'": '&apos;' }[c])).replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F]/g, '');
const abs = (u) => (u.startsWith('http') ? u : SITE_URL + u);
const tag = (k, v) => (v ? `<g:${k}>${x(v)}</g:${k}>` : '');

/** Google Merchant Center product feed (RSS 2.0). Add this address in Merchant Center under Products, Feeds. */
export async function GET() {
  const cards = await allProducts().catch(() => []);
  const details = await Promise.all(cards.map((c) => api(`/api/products/${encodeURIComponent(c.handle)}`).catch(() => null)));
  const items = [];
  for (const p of details.filter(Boolean)) {
    for (const v of p.variants) {
      const opt = Object.values(v.options || {}).join(' / ');
      const url = `${SITE_URL}/products/${p.handle}${p.variants.length > 1 ? `?v=${v.id}` : ''}`;
      items.push(`<item>
${tag('id', v.sku)}${tag('item_group_id', p.variants.length > 1 ? p.handle : '')}
<title>${x(opt ? `${p.title} (${opt})` : p.title)}</title>
<link>${x(url)}</link>
<description>${x(p.description || p.title)}</description>
${p.images[0] ? tag('image_link', abs(p.images[0])) : ''}
${tag('availability', v.inStock ? 'in stock' : 'out of stock')}
${tag('condition', 'new')}
${tag('price', `${Number(v.mrp).toFixed(2)} INR`)}
${Number(v.price) < Number(v.mrp) ? tag('sale_price', `${Number(v.price).toFixed(2)} INR`) : ''}
${p.brand ? tag('brand', p.brand) : ''}
${v.gtin ? tag('gtin', v.gtin) : tag('identifier_exists', 'no')}
${tag('product_type', p.category?.name)}
</item>`.replace(/\n+/g, '\n'));
    }
  }
  const xml = `<?xml version="1.0" encoding="UTF-8"?>
<rss version="2.0" xmlns:g="http://base.google.com/ns/1.0"><channel>
<title>${x(SHOP.name)}</title><link>${x(SITE_URL)}</link><description>${x(SHOP.name)} products</description>
${items.join('\n')}
</channel></rss>`;
  return new Response(xml, { headers: { 'Content-Type': 'application/xml; charset=utf-8' } });
}
