import { notFound } from 'next/navigation';
import ProductCard from '../../../components/ProductCard';
import { api } from '../../../lib/api';

export const dynamic = 'force-dynamic';

async function load(params) {
  const { name } = await params;
  const brand = decodeURIComponent(name);
  const brands = (await api('/api/brands').catch(() => null)) || [];
  const match = brands.find((b) => b.toLowerCase() === brand.toLowerCase());
  if (!match) return null;
  const found = await api(`/api/products?${new URLSearchParams({ brand: match })}`).catch(() => null);
  return { brand: match, items: found?.items || [] };
}

export async function generateMetadata({ params }) {
  const d = await load(params);
  return d ? { title: `${d.brand} products`, description: `Buy ${d.brand} products online.`, alternates: { canonical: `/brands/${encodeURIComponent(d.brand)}` } } : {};
}

export default async function BrandPage({ params }) {
  const d = await load(params);
  if (!d) notFound();
  return (
    <article className="policypage guide">
      <p className="muted small"><a href="/brands">Brands</a></p>
      <h1>{d.brand}</h1>
      {d.items.length ? <div className="grid">{d.items.map((p) => <ProductCard key={p.handle} p={p} />)}</div> : <p className="muted">No products from this brand right now.</p>}
    </article>
  );
}
