import { api, rupees } from '../lib/api';
import ProductCard from '../components/ProductCard';
import { Icon } from '../components/Icons';

const ICONS = ['home', 'kitchen', 'desk', 'accessories'];

export default async function Home({ searchParams }) {
  const { q = '', category = '', page = '0' } = await searchParams;
  const query = new URLSearchParams({ q, category, page });
  const [categories, products] = await Promise.all([api('/api/categories'), api(`/api/products?${query}`)]);
  const link = (p) => `/?${new URLSearchParams({ q, category, page: p })}`;

  const items = products.items;
  const browsing = !q && !category && products.page === 0;
  const deals = [...items].filter((p) => p.inStock && p.discountPercent > 0).sort((a, b) => b.discountPercent - a.discountPercent).slice(0, 8);
  const cheap = items.filter((p) => p.inStock && Number(p.price) <= 499).slice(0, 8);
  const heading = q ? `Results for "${q}"` : category ? categories.find((c) => c.handle === category)?.name || 'Products' : 'All products';

  return (
    <>
      {browsing && (
        <div className="promos" aria-label="Offers">
          <div className="promo-card p1"><p>Today's deals</p><h2>{deals[0] ? `Up to ${deals[0].discountPercent}% off` : 'Fresh arrivals'}</h2><a href="#deals">Shop deals</a></div>
          <div className="promo-card p2"><p>Free delivery</p><h2>On bigger orders</h2><a href="#all">Start shopping</a></div>
          <div className="promo-card p3"><p>Collect from the shop</p><h2>No delivery charge</h2><a href="#all">Order for pickup</a></div>
        </div>
      )}

      <section id="categories" className="sec">
        {browsing ? (
          <>
            <h2>Shop by category</h2>
            <div className="cats">
              {categories.map((c, i) => (
                <a key={c.handle} href={`/?category=${c.handle}`} className="cat">
                  <span className="tile"><Icon name={ICONS.includes(c.handle) ? c.handle : 'tag'} size={34} /></span>{c.name}
                </a>
              ))}
            </div>
          </>
        ) : (
          <div className="pills">
            <a href="/" className={category === '' && !q ? 'on' : ''}>All</a>
            {categories.map((c) => <a key={c.handle} href={`/?category=${c.handle}`} className={category === c.handle ? 'on' : ''}>{c.name}</a>)}
          </div>
        )}
      </section>

      {browsing && deals.length >= 2 && (
        <section id="deals" className="sec">
          <h2>Best deals</h2>
          <div className="rail">{deals.map((p) => <ProductCard key={p.handle} p={p} />)}</div>
        </section>
      )}
      {browsing && cheap.length >= 2 && (
        <section className="sec">
          <h2>Under {rupees(499)}</h2>
          <div className="rail">{cheap.map((p) => <ProductCard key={p.handle} p={p} />)}</div>
        </section>
      )}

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
