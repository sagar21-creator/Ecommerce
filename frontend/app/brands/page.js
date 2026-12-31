import { api } from '../../lib/api';

export const dynamic = 'force-dynamic';
export const metadata = { title: 'Brands', description: 'All the brands we sell.', alternates: { canonical: '/brands' } };

export default async function Brands() {
  const brands = (await api('/api/brands').catch(() => null)) || [];
  return (
    <article className="policypage guide">
      <h1>Brands</h1>
      <p className="muted">Every brand we stock.</p>
      <ul className="guidelist">{brands.map((b) => <li key={b}><a href={`/brands/${encodeURIComponent(b)}`}>{b}</a></li>)}</ul>
    </article>
  );
}
