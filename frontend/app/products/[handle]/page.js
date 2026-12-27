import { notFound, permanentRedirect } from 'next/navigation';
import { SITE_URL, SHOP } from '../../../lib/site';
import { api, rupees } from '../../../lib/api';
import AddToCart from '../../../components/AddToCart';

const load = (handle) => api(`/api/products/${encodeURIComponent(handle)}`);

const abs = (u) => (u.startsWith('http') ? u : SITE_URL + u);

export async function generateMetadata({ params }) {
  const handle = (await params).handle;
  const p = await load(handle);
  if (!p) return {};
  const description = (p.description || '').slice(0, 160);
  return {
    title: p.title, description,
    alternates: { canonical: `/products/${p.handle}` },
    openGraph: { title: p.title, description, type: 'website', url: `/products/${p.handle}`, images: p.images[0] ? [abs(p.images[0])] : [] },
  };
}

export default async function ProductPage({ params, searchParams }) {
  const handle = (await params).handle;
  const p = await load(handle);
  if (!p) {
    // an old link after the product's handle was changed
    const moved = await api(`/api/redirect?path=${encodeURIComponent('/products/' + handle)}`).catch(() => null);
    if (moved?.to) permanentRedirect(moved.to);
    notFound();
  }
  const { v } = await searchParams;
  const chosen = p.variants.find((x) => String(x.id) === v) || p.variants.find((x) => x.inStock) || p.variants[0];
  if (!chosen) notFound();

  const inStock = p.variants.some((x) => x.inStock);
  const prices = p.variants.map((x) => Number(x.price));
  const jsonLd = {
    '@context': 'https://schema.org', '@type': 'Product', name: p.title, description: p.description,
    image: p.images.map(abs), sku: chosen.sku, brand: p.brand ? { '@type': 'Brand', name: p.brand } : undefined,
    ...(chosen.gtin ? { gtin: chosen.gtin } : {}),
    offers: {
      '@type': 'AggregateOffer', priceCurrency: 'INR', lowPrice: Math.min(...prices), highPrice: Math.max(...prices), offerCount: p.variants.length,
      availability: inStock ? 'https://schema.org/InStock' : 'https://schema.org/OutOfStock', url: `${SITE_URL}/products/${p.handle}`,
      seller: { '@type': 'Organization', name: SHOP.name },
    },
  };

  return (
    <div className="detail">
      <script type="application/ld+json" dangerouslySetInnerHTML={{ __html: JSON.stringify(jsonLd).replace(/</g, '\\u003c') }} />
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
