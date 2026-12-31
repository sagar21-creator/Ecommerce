import ProductCard from '../../../components/ProductCard';
import Bundle from '../../../components/Bundle';
import Reviews from '../../../components/Reviews';
import Stars from '../../../components/Stars';
import PinCheck from '../../../components/PinCheck';
import Trust from '../../../components/Trust';
import { notFound, permanentRedirect } from 'next/navigation';
import { SITE_URL, SHOP, getDelivery } from '../../../lib/site';
import { api, rupees } from '../../../lib/api';
import BuyBox from '../../../components/BuyBox';
import Gallery from '../../../components/Gallery';
import RecentlyViewed from '../../../components/RecentlyViewed';
import { Icon } from '../../../components/Icons';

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

  const rv = await api(`/api/products/${handle}/reviews`).catch(() => null);
  const together = chosen.inStock ? await api(`/api/products/${handle}/together`).catch(() => null) : null;
  const related = ((await api(`/api/products?category=${p.category.handle}`).catch(() => null))?.items || []).filter((x) => x.handle !== p.handle && x.inStock).slice(0, 10);
  const inStock = p.variants.some((x) => x.inStock);
  const prices = p.variants.map((x) => Number(x.price));
  const jsonLd = {
    '@context': 'https://schema.org', '@type': 'Product', name: p.title, description: p.description,
    image: p.images.map(abs), sku: chosen.sku, brand: p.brand ? { '@type': 'Brand', name: p.brand } : undefined,
    ...(chosen.gtin ? { gtin: chosen.gtin } : {}),
    ...(rv && rv.count > 0 ? { aggregateRating: { '@type': 'AggregateRating', ratingValue: rv.average, reviewCount: rv.count } } : {}),
    offers: {
      '@type': 'AggregateOffer', priceCurrency: 'INR', lowPrice: Math.min(...prices), highPrice: Math.max(...prices), offerCount: p.variants.length,
      availability: inStock ? 'https://schema.org/InStock' : 'https://schema.org/OutOfStock', url: `${SITE_URL}/products/${p.handle}`,
      seller: { '@type': 'Organization', name: SHOP.name },
    },
  };

  return (
    <>
    <div className="detail">
      <script type="application/ld+json" dangerouslySetInnerHTML={{ __html: JSON.stringify(jsonLd).replace(/</g, '\\u003c') }} />
      <Gallery images={p.images} title={p.title} />
      <div>
        <p className="crumbs"><a href="/">Home</a> / <a href={`/?category=${p.category.handle}`}>{p.category.name}</a></p>
        {p.brand && <a className="chip" href={`/?brand=${encodeURIComponent(p.brand)}`}>{p.brand} ›</a>}
        <h1 style={{ marginTop: 10 }}>{p.title}</h1>
        {rv && rv.count > 0 && <a className="rlink" href="#reviews"><Stars value={rv.average} /> <b>{rv.average.toFixed(1)}</b> <span>({rv.count})</span></a>}
        <p className="price"><strong>{rupees(chosen.price)}</strong>{Number(chosen.mrp) > Number(chosen.price) && <s>{rupees(chosen.mrp)}</s>}{chosen.discountPercent > 0 && <em>{chosen.discountPercent}% off</em>}</p>
        <p className="small muted">{Number(chosen.mrp) > Number(chosen.price) && <b className="save">You save {rupees(Number(chosen.mrp) - Number(chosen.price))}. </b>}Inclusive of all taxes</p>
        {p.variants.length > 1 && (
          <div className="options" role="group" aria-label="Choose a size">
            {p.variants.map((x) => (
              <a key={x.id} href={`?v=${x.id}`} className={x.id === chosen.id ? 'on' : ''} aria-current={x.id === chosen.id}>
                {Object.values(x.options).join(' / ') || x.sku}
              </a>
            ))}
          </div>
        )}
        <p><b style={{ color: chosen.inStock ? 'var(--ok)' : 'var(--bad)' }}>{chosen.inStock ? 'In stock' : 'Out of stock'}</b></p>
        <BuyBox price={Number(chosen.price)} mrp={Number(chosen.mrp)} variantId={chosen.id} inStock={chosen.inStock} handle={p.handle} title={p.title} />
        <PinCheck states={(await getDelivery()).stateList} />
        <ul className="perks">
          <li><Icon name="truck" size={18} />Courier delivery or free pickup from the shop</li>
          <li><Icon name="shield" size={18} />Pay in full, or part now and the rest on delivery</li>
          <li><Icon name="box" size={18} />Returns for damaged, expired or not-as-shown items</li>
        </ul>
        <div className="acc">
          {p.description && <details open><summary>About this product</summary><p>{p.description}</p></details>}
          {p.features.length > 0 && <details open><summary>Key features</summary><ul>{p.features.map((f) => <li key={f}>{f}</li>)}</ul></details>}
          {Object.keys(p.specifications).length > 0 && <details><summary>Details</summary><dl>{Object.entries(p.specifications).map(([k, val]) => <div key={k}><dt>{k}</dt><dd>{val}</dd></div>)}</dl></details>}
          <details><summary>Delivery, payment and returns</summary>
            <p>Courier delivery to selected states, or free pickup from the shop. You can pay in full online, or part now and the rest in cash on delivery.</p>
            <p>Returns are accepted only if an item arrives damaged, expired or not as shown. <a href="/policies/returns">Read the returns policy</a>.</p>
          </details>
        </div>
        <p className="policy">Returns are accepted only if an item arrives damaged, expired or not as shown. Please record a video when you open the parcel.</p>
      </div>
    </div>
    {together?.items?.length > 0 && <Bundle basis={together.basis} items={together.items} current={{ title: p.title, image: p.images[0], price: chosen.price, mrp: chosen.mrp, variantId: chosen.id }} />}
    {related.length > 0 && (
      <section className="sec">
        <div className="sechead"><h2>You may also like</h2><a href={`/?category=${p.category.handle}`}>View all</a></div>
        <div className="rail">{related.map((x) => <ProductCard key={x.handle} p={x} />)}</div>
      </section>
    )}
    <Reviews handle={p.handle} />
    <Trust />
    <RecentlyViewed exclude={p.handle} />
    </>
  );
}
