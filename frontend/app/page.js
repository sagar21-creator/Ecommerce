import { api, rupees } from '../lib/api';
import ProductCard from '../components/ProductCard';
import Hero from '../components/Hero';
import { Icon } from '../components/Icons';

const ICONS = ['skin-care', 'hair-care', 'body-care', 'sun-care', 'health'];
const SEASONS = [
  { handle: 'winter-care-pack', tone: 'winter', eyebrow: 'Winter care pack', title: 'Soft skin, all season', note: 'Cleansers, creams and balms', cta: 'Shop now' },
  { handle: 'summer-glow-pack', tone: 'summer', eyebrow: 'Summer glow pack', title: 'Sun-ready skin', note: 'Sunscreens, gels and face washes', cta: 'Shop now' },
  { handle: 'autumn-repair-pack', tone: 'autumn', eyebrow: 'Autumn repair pack', title: 'Repair and renew', note: 'Serums and hair repair', cta: 'Shop now' },
  { handle: 'health-immunity', tone: 'health', eyebrow: 'Health and vitamins', title: 'Your daily vitamins', note: 'NOW Foods and Centrum', cta: 'Shop now' },
];
const ART = Object.fromEntries(SEASONS.map((x) => [x.handle, x.tone]));
const safe = (path) => api(path).then((r) => r || null).catch(() => null);

function Rail({ title, href, items }) {
  return (
    <section className="sec">
      <div className="sechead"><h2>{title}</h2>{href && <a href={href}>See all <Icon name="chevron" size={14} /></a>}</div>
      <div className="rail">{items.map((p) => <ProductCard key={p.handle} p={p} />)}</div>
    </section>
  );
}

export default async function Home({ searchParams }) {
  const { q = '', category = '', brand = '', collection = '', page = '0' } = await searchParams;
  const query = new URLSearchParams({ q, category, brand, collection, page });
  const [categories, collections, brands, products] = await Promise.all([
    api('/api/categories'), safe('/api/collections').then((c) => c || []), safe('/api/brands').then((b) => b || []), api(`/api/products?${query}`),
  ]);
  const link = (p) => `/?${new URLSearchParams({ q, category, brand, collection, page: p })}`;

  const items = products.items;
  const browsing = !q && !category && !brand && !collection && products.page === 0;

  // Season packs drive the banners; two collections also get a product row
  const packs = browsing ? SEASONS.filter((x) => collections.some((c) => c.handle === x.handle)) : [];
  const packItems = await Promise.all(packs.map((x) => safe(`/api/products?collection=${x.handle}`)));
  const railHandles = browsing ? ['winter-care-pack', 'best-sellers'].filter((h) => collections.some((c) => c.handle === h)) : [];
  const featured = railHandles.map((h) => collections.find((c) => c.handle === h));
  const featuredItems = await Promise.all(railHandles.map((h) => safe(`/api/products?collection=${h}`)));

  const deals = items.filter((p) => p.inStock && p.discountPercent > 0).sort((a, b) => b.discountPercent - a.discountPercent).slice(0, 8);
  const cheap = items.filter((p) => p.inStock && Number(p.price) <= 499).slice(0, 8);
  const heading = q ? `Results for "${q}"`
    : brand ? brand
    : collection ? collections.find((c) => c.handle === collection)?.name || 'Collection'
    : category ? categories.find((c) => c.handle === category)?.name || 'Products' : 'All products';

  const slides = packs.length
    ? packs.map((x, i) => ({ ...x, art: `/sample/banner-${x.tone}.svg`, href: `/?collection=${x.handle}`, images: (packItems[i]?.items || []).map((p) => p.image).filter(Boolean) }))
    : [{ tone: 'winter', eyebrow: "Today's deals", title: deals[0] ? `Up to ${deals[0].discountPercent}% off` : 'Fresh arrivals', cta: 'Shop deals', href: '#deals', art: '/sample/banner-winter.svg', images: items.slice(0, 3).map((p) => p.image).filter(Boolean) }];

  return (
    <>
      {browsing && <Hero slides={slides} />}

      {browsing && brands.length > 0 && (
        <section className="sec">
          <h2>Shop by brand</h2>
          <div className="brands">{brands.map((b) => <a key={b} href={`/?brand=${encodeURIComponent(b)}`} className="brandchip">{b}</a>)}</div>
        </section>
      )}

      <section id="categories" className="sec">
        {browsing ? (
          <>
            <h2>Shop by category</h2>
            <div className="cats">
              {categories.map((c) => (
                <a key={c.handle} href={`/?category=${c.handle}`} className="cat">
                  <span className="tile"><Icon name={ICONS.includes(c.handle) ? c.handle : 'tag'} size={34} /></span>{c.name}
                </a>
              ))}
            </div>
          </>
        ) : (
          <div className="pills">
            <a href="/" className={!category && !collection && !brand && !q ? 'on' : ''}>All</a>
            {categories.map((c) => <a key={c.handle} href={`/?category=${c.handle}`} className={category === c.handle ? 'on' : ''}>{c.name}</a>)}
            {collections.map((c) => <a key={c.handle} href={`/?collection=${c.handle}`} className={`alt${collection === c.handle ? ' on' : ''}`}>{c.name}</a>)}
          </div>
        )}
      </section>

      {browsing && collections.length > 0 && (
        <section className="sec">
          <h2>Packs and collections</h2>
          <div className="colls">
            {collections.map((c, i) => (
              <a key={c.handle} href={`/?collection=${c.handle}`} className={`coll c${i % 4}`}>
                <span className="cpic" style={ART[c.handle] ? { backgroundImage: `url(/sample/banner-${ART[c.handle]}.svg)` } : undefined}>{c.image && <img src={c.image} alt="" loading="lazy" />}</span>
                <b>{c.name}</b>
              </a>
            ))}
          </div>
        </section>
      )}

      {browsing && deals.length >= 2 && <div id="deals"><Rail title="Best deals" items={deals} /></div>}
      {featured.map((c, i) => featuredItems[i]?.items?.length >= 2 && (
        <Rail key={c.handle} title={c.name} href={`/?collection=${c.handle}`} items={featuredItems[i].items} />
      ))}
      {browsing && cheap.length >= 2 && <Rail title={`Under ${rupees(499)}`} items={cheap} />}

      <section id="all" className="sec">
        <h2>{heading}</h2>
        {items.length === 0 && <p className="muted">No products found. Try another search or category.</p>}
        <div className="grid">{items.map((p) => <ProductCard key={p.handle} p={p} />)}</div>
        <div className="pager">
          {products.page > 0 && <a href={link(products.page - 1)}>Previous</a>}
          {products.page + 1 < products.totalPages && <a href={link(products.page + 1)}>Next</a>}
        </div>
      </section>
    </>
  );
}
