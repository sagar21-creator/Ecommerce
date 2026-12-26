import { api, rupees } from '../lib/api';
import ProductCard from '../components/ProductCard';
import Hero from '../components/Hero';
import { Icon } from '../components/Icons';

const ICONS = ['home', 'kitchen', 'desk', 'accessories'];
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
  const { q = '', category = '', collection = '', page = '0' } = await searchParams;
  const query = new URLSearchParams({ q, category, collection, page });
  const [categories, collections, products] = await Promise.all([
    api('/api/categories'), safe('/api/collections').then((c) => c || []), api(`/api/products?${query}`),
  ]);
  const link = (p) => `/?${new URLSearchParams({ q, category, collection, page: p })}`;

  const items = products.items;
  const browsing = !q && !category && !collection && products.page === 0;

  // Rails for the first two collections (only when browsing the front page)
  const featured = browsing ? collections.slice(0, 2) : [];
  const featuredItems = await Promise.all(featured.map((c) => safe(`/api/products?collection=${c.handle}`)));

  const deals = items.filter((p) => p.inStock && p.discountPercent > 0).sort((a, b) => b.discountPercent - a.discountPercent).slice(0, 8);
  const cheap = items.filter((p) => p.inStock && Number(p.price) <= 499).slice(0, 8);
  const heading = q ? `Results for "${q}"`
    : collection ? collections.find((c) => c.handle === collection)?.name || 'Collection'
    : category ? categories.find((c) => c.handle === category)?.name || 'Products' : 'All products';

  const slides = [
    { tone: 'p1', eyebrow: "Today's deals", title: deals[0] ? `Up to ${deals[0].discountPercent}% off` : 'Fresh arrivals', cta: 'Shop deals', href: '#deals', image: items[0]?.image },
    { tone: 'p2', eyebrow: 'Free delivery', title: 'On bigger orders', cta: 'Start shopping', href: '#all', image: items[1]?.image },
    { tone: 'p3', eyebrow: 'Collect from the shop', title: 'No delivery charge', cta: 'Order for pickup', href: '#all', image: items[2]?.image },
  ];

  return (
    <>
      {browsing && <Hero slides={slides} />}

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
            <a href="/" className={!category && !collection && !q ? 'on' : ''}>All</a>
            {categories.map((c) => <a key={c.handle} href={`/?category=${c.handle}`} className={category === c.handle ? 'on' : ''}>{c.name}</a>)}
            {collections.map((c) => <a key={c.handle} href={`/?collection=${c.handle}`} className={`alt${collection === c.handle ? ' on' : ''}`}>{c.name}</a>)}
          </div>
        )}
      </section>

      {browsing && collections.length > 0 && (
        <section className="sec">
          <h2>Collections</h2>
          <div className="colls">
            {collections.map((c, i) => (
              <a key={c.handle} href={`/?collection=${c.handle}`} className={`coll c${i % 4}`}>
                <span className="cpic">{c.image && <img src={c.image} alt="" loading="lazy" />}</span>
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
