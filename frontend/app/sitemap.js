import { SITE_URL } from '../lib/site';
import { api } from '../lib/api';
import { allProducts } from '../lib/catalog';
import { policies } from '../lib/policies';
import { INGREDIENTS } from '../lib/ingredients';
import { DELIVERY } from '../lib/site';

export const dynamic = 'force-dynamic';

export default async function sitemap() {
  const [products, categories, collections, brands] = await Promise.all([
    allProducts().catch(() => []), api('/api/categories').catch(() => []), api('/api/collections').catch(() => []), api('/api/brands').catch(() => []),
  ]);
  return [
    { url: `${SITE_URL}/`, changeFrequency: 'daily', priority: 1 },
    ...(categories || []).map((c) => ({ url: `${SITE_URL}/?category=${c.handle}`, changeFrequency: 'daily', priority: 0.7 })),
    ...(collections || []).map((c) => ({ url: `${SITE_URL}/?collection=${c.handle}`, changeFrequency: 'daily', priority: 0.7 })),
    ...products.map((p) => ({ url: `${SITE_URL}/products/${p.handle}`, changeFrequency: 'weekly', priority: 0.8 })),
    { url: `${SITE_URL}/brands`, changeFrequency: 'weekly', priority: 0.6 },
    ...(brands || []).map((b) => ({ url: `${SITE_URL}/brands/${encodeURIComponent(b)}`, changeFrequency: 'weekly', priority: 0.6 })),
    { url: `${SITE_URL}/help`, changeFrequency: 'monthly', priority: 0.4 },
    { url: `${SITE_URL}/ingredients`, changeFrequency: 'monthly', priority: 0.5 },
    ...INGREDIENTS.map((g) => ({ url: `${SITE_URL}/ingredients/${g.slug}`, changeFrequency: 'monthly', priority: 0.5 })),
    ...Object.keys(policies(DELIVERY)).map((s) => ({ url: `${SITE_URL}/policies/${s}`, changeFrequency: 'yearly', priority: 0.2 })),
  ];
}
