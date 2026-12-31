import { SITE_URL } from '../lib/site';
import { api } from '../lib/api';
import { allProducts } from '../lib/catalog';
import { policies } from '../lib/policies';
import { DELIVERY } from '../lib/site';

export const dynamic = 'force-dynamic';

export default async function sitemap() {
  const [products, categories, collections] = await Promise.all([
    allProducts().catch(() => []), api('/api/categories').catch(() => []), api('/api/collections').catch(() => []),
  ]);
  return [
    { url: `${SITE_URL}/`, changeFrequency: 'daily', priority: 1 },
    ...(categories || []).map((c) => ({ url: `${SITE_URL}/?category=${c.handle}`, changeFrequency: 'daily', priority: 0.7 })),
    ...(collections || []).map((c) => ({ url: `${SITE_URL}/?collection=${c.handle}`, changeFrequency: 'daily', priority: 0.7 })),
    ...products.map((p) => ({ url: `${SITE_URL}/products/${p.handle}`, changeFrequency: 'weekly', priority: 0.8 })),
    ...Object.keys(policies(DELIVERY)).map((s) => ({ url: `${SITE_URL}/policies/${s}`, changeFrequency: 'yearly', priority: 0.2 })),
  ];
}
