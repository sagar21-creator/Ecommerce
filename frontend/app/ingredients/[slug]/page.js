import { notFound } from 'next/navigation';
import ProductCard from '../../../components/ProductCard';
import { INGREDIENTS } from '../../../lib/ingredients';
import { api } from '../../../lib/api';

export function generateStaticParams() {
  return INGREDIENTS.map((g) => ({ slug: g.slug }));
}

export async function generateMetadata({ params }) {
  const { slug } = await params;
  const g = INGREDIENTS.find((x) => x.slug === slug);
  return g ? { title: `${g.name}: what it is and how it is used`, description: `${g.what} ${g.use}`, alternates: { canonical: `/ingredients/${g.slug}` } } : {};
}

export default async function Guide({ params }) {
  const { slug } = await params;
  const g = INGREDIENTS.find((x) => x.slug === slug);
  if (!g) notFound();
  const found = await api(`/api/products?q=${encodeURIComponent(g.q)}`).catch(() => null);
  const items = found?.items || [];
  return (
    <article className="policypage guide">
      <p className="muted small"><a href="/ingredients">Ingredient guide</a> / {g.kind}</p>
      <h1>{g.name}</h1>
      <div className="facts">
        <div><h2>What it is</h2><p>{g.what}</p></div>
        <div><h2>How it is used</h2><p>{g.use}</p></div>
        <div><h2>Good to know</h2><p>{g.know}</p></div>
      </div>
      {items.length > 0 ? (
        <section className="sec" style={{ padding: 0 }}>
          <div className="sechead"><h2>Products with {g.name.toLowerCase()}</h2><a href={`/?q=${encodeURIComponent(g.q)}`}>View all</a></div>
          <div className="rail">{items.slice(0, 10).map((p) => <ProductCard key={p.handle} p={p} />)}</div>
        </section>
      ) : <p className="muted">We do not have a product with {g.name.toLowerCase()} right now.</p>}
      <p className="note">This page is general information, not medical advice. Always read the label on the pack.</p>
    </article>
  );
}
