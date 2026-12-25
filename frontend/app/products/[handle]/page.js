import { notFound } from 'next/navigation';
import { api, rupees } from '../../../lib/api';
import AddToCart from '../../../components/AddToCart';

const load = (handle) => api(`/api/products/${encodeURIComponent(handle)}`);

export async function generateMetadata({ params }) {
  const p = await load((await params).handle);
  return p ? { title: p.title, description: p.description } : {};
}

export default async function ProductPage({ params, searchParams }) {
  const p = await load((await params).handle);
  if (!p) notFound();
  const { v } = await searchParams;
  const chosen = p.variants.find((x) => String(x.id) === v) || p.variants.find((x) => x.inStock) || p.variants[0];
  if (!chosen) notFound();

  return (
    <div className="detail">
      <div className="pic">{p.images[0] ? <img src={p.images[0]} alt={p.title} /> : <b>{p.title[0]}</b>}</div>
      <div>
        <p className="muted">{p.category.name}</p>
        <h1>{p.title}</h1>
        <p className="price"><strong>{rupees(chosen.price)}</strong> <s>{rupees(chosen.mrp)}</s> <em>{chosen.discountPercent}% off</em></p>
        {p.variants.length > 1 && (
          <div className="options">
            {p.variants.map((x) => (
              <a key={x.id} href={`?v=${x.id}`} className={x.id === chosen.id ? 'on' : ''}>
                {Object.values(x.options).join(' / ') || x.sku}
              </a>
            ))}
          </div>
        )}
        <p>{chosen.inStock ? 'In stock' : 'Out of stock'}</p>
        <p>{p.description}</p>
        <ul>{p.features.map((f) => <li key={f}>{f}</li>)}</ul>
        <dl>{Object.entries(p.specifications).map(([k, val]) => <div key={k}><dt>{k}</dt><dd>{val}</dd></div>)}</dl>
        <p className="policy">Returns are accepted only if an item arrives damaged, expired or not as shown. Please record an unboxing video when you open the parcel.</p>
        <AddToCart variantId={chosen.id} inStock={chosen.inStock} />
      </div>
    </div>
  );
}
