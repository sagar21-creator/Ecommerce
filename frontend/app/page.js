import { api, rupees } from '../lib/api';
import ProductCard from '../components/ProductCard';
import Hero from '../components/Hero';
import { Icon } from '../components/Icons';
import Marquee from '../components/Marquee';
import QueryShelf from '../components/QueryShelf';
import Statement from '../components/Statement';
import Routine from '../components/Routine';
import DealRow from '../components/DealRow';
import RecentlyViewed from '../components/RecentlyViewed';

const ICONS = ['skin-care', 'hair-care', 'body-care', 'sun-care', 'health'];
const SEASONS = [
  { handle: 'winter-care-pack', tone: 'winter', eyebrow: 'Winter care pack', title: 'Soft skin, all season', note: 'Cleansers, creams and balms', cta: 'Shop now' },
  { handle: 'summer-glow-pack', tone: 'summer', eyebrow: 'Summer glow pack', title: 'Sun-ready skin', note: 'Sunscreens, gels and face washes', cta: 'Shop now' },
  { handle: 'autumn-repair-pack', tone: 'autumn', eyebrow: 'Autumn repair pack', title: 'Repair and renew', note: 'Serums and hair repair', cta: 'Shop now' },
  { handle: 'health-immunity', tone: 'health', eyebrow: 'Health and vitamins', title: 'Your daily vitamins', note: 'NOW Foods and Centrum', cta: 'Shop now' },
];
// Free-to-use Unsplash photos (Unsplash License). If one ever fails to load, the banner keeps its plain colour.
const U = (id) => `https://images.unsplash.com/${id}?auto=format&fit=crop&q=70&w=1600`;
const PHOTOS = {
  winter: U('photo-1774620714979-2c258294fa48'),
  summer: U('photo-1741896136777-deb999cab264'),
  autumn: U('photo-1774620714979-2c258294fa48'),
  health: U('photo-1734607402878-eeb4233cea86'),
};
const ART = Object.fromEntries(SEASONS.map((x) => [x.handle, x.tone]));
const HIDDEN = ['skin-routine']; // shown as its own section, not in the collection lists
const safe = (path) => api(path).then((r) => r || null).catch(() => null);

function Rail({ title, href, items }) {
  return (
    <section className="sec">
      <div className="sechead"><h2>{title}</h2>{href && <a href={href}>View all</a>}</div>
      <div className="rail">{items.map((p) => <ProductCard key={p.handle} p={p} />)}</div>
    </section>
  );
}

export default async function Home({ searchParams }) {
  const { q = '', category = '', brand = '', collection = '', page = '0' } = await searchParams;
  const query = new URLSearchParams({ q, category, brand, collection, page });
  let [categories, collections, brands, products, banners] = await Promise.all([
    api('/api/categories'), safe('/api/collections').then((c) => c || []), safe('/api/brands').then((b) => b || []), api(`/api/products?${query}`), safe('/api/banners').then((b) => b || []),
  ]);
  collections = collections.filter((c) => !HIDDEN.includes(c.handle));
  const link = (p) => `/?${new URLSearchParams({ q, category, brand, collection, page: p })}`;

  const items = products.items;
  const browsing0 = !q && !category && !brand && !collection && products.page === 0;
  const browsing = browsing0;
  const routine = browsing0 ? await safe('/api/products?collection=skin-routine') : null;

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

  const own = banners.map((b) => ({ tone: 'shop', eyebrow: b.eyebrow, title: b.title, note: b.note, cta: b.cta, href: b.href, art: b.image, images: [] }));
  const slides = own.length ? own : packs.length
    ? packs.map((x, i) => ({ ...x, art: PHOTOS[x.tone], href: `/?collection=${x.handle}`, images: (packItems[i]?.items || []).map((p) => p.image).filter(Boolean) }))
    : [{ tone: 'winter', eyebrow: "Today's deals", title: deals[0] ? `Up to ${deals[0].discountPercent}% off` : 'Fresh arrivals', cta: 'Shop deals', href: '#deals', art: PHOTOS.winter, images: items.slice(0, 3).map((p) => p.image).filter(Boolean) }];

  const best = featuredItems[railHandles.indexOf('best-sellers')]?.items || [];
  const savings = [...items].filter((p) => p.inStock && p.discountPercent > 0).sort((a, b) => b.discountPercent - a.discountPercent).slice(0, 6);

  return (
    <>
      {browsing && <Hero slides={slides} />}

      {browsing && (
        <section className="sec">
          <div className="trust">
            <div><Icon name="truck" size={26} /><b>Courier or pickup</b><span>Free pickup from the shop</span></div>
            <div><Icon name="shield" size={26} /><b>Part payment</b><span>Pay part now, rest on delivery</span></div>
            <div><Icon name="box" size={26} /><b>Careful packing</b><span>Every parcel checked</span></div>
            <div><Icon name="undo" size={26} /><b>Easy claims</b><span>Damaged, expired or not as shown</span></div>
          </div>
        </section>
      )}

      {browsing && <Marquee words={['Sold directly by the shop', 'Careful packing', 'Free pickup', 'Part payment on delivery', 'Easy claims for damaged items']} />}

      <section id="categories" className="sec">
        {browsing ? (
          <>
            <h2>Shop by category</h2>
            <div className="cats">
              {categories.map((c) => (
                <a key={c.handle} href={`/?category=${c.handle}`} className="cat">
                  <span className="tile"><Icon name={ICONS.includes(c.handle) ? c.handle : 'tag'} size={30} /></span>{c.name}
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
          <div className="sechead"><h2>Everyday essentials</h2></div>
          <div className="mosaic">
            {collections.slice(0, 5).map((c, i) => (
              <a key={c.handle} href={`/?collection=${c.handle}`} className={`mtile c${i}`}>
                {c.image && <img src={c.image} alt="" loading="lazy" />}
                <span>{c.name}<small>Shop now</small></span>
              </a>
            ))}
          </div>
        </section>
      )}

      {browsing && best.length >= 2 && (
        <section className="dark">
          <div className="sechead"><div><h2>Best sellers</h2><p>What shoppers buy most</p></div><a href="/?collection=best-sellers">View all</a></div>
          <div className="rail">{best.map((p) => <ProductCard key={p.handle} p={p} />)}</div>
        </section>
      )}

      {browsing && savings.length >= 2 && (
        <section id="deals" className="sec">
          <div className="sechead"><div><h2>Biggest savings</h2><p>Highest discounts right now</p></div></div>
          <div className="deals">{savings.map((p) => <DealRow key={p.handle} p={p} />)}</div>
        </section>
      )}

      {browsing && <Statement stats={[{ n: brands.length, label: 'brands' }, { n: categories.length, label: 'categories' }, { n: collections.length, label: 'curated collections' }]} />}

      {browsing && <QueryShelf id="h-ing" title="Shop by ingredient" sub="Look for what is inside" entries={[
        { label: 'Niacinamide', q: 'niacinamide' }, { label: 'Vitamin C', q: 'vitamin c' }, { label: 'Hyaluronic acid', q: 'hyaluronic' },
        { label: 'Retinol', q: 'retinol' }, { label: 'Ceramides', q: 'ceramide' }, { label: 'Salicylic acid', q: 'salicylic' }, { label: 'Zinc', q: 'zinc' }]} />}
      {browsing && <QueryShelf id="h-con" title="Shop by concern" sub="Start from what you want to fix" entries={[
        { label: 'Dry skin', q: 'dry skin' }, { label: 'Acne', q: 'acne' }, { label: 'Dullness', q: 'brightening' }, { label: 'Sun protection', q: 'spf' },
        { label: 'Hair care', q: 'hair' }, { label: 'Immunity', q: 'immunity' }, { label: 'Sensitive skin', q: 'sensitive' }]} />}
      {browsing && <QueryShelf id="h-price" kind="price" title="Shop by price" entries={[
        { label: 'Under ₹499', q: 'under 499' }, { label: 'Under ₹999', q: 'under 999' }, { label: 'Under ₹1,499', q: 'under 1499' }, { label: 'Under ₹1,999', q: 'under 1999' }]} />}

      {browsing && brands.length > 0 && (
        <section className="sec">
          <div className="sechead"><h2>Shop by brand</h2></div>
          <div className="brandrow">{brands.map((b) => <a key={b} href={`/?brand=${encodeURIComponent(b)}`}>{b}</a>)}</div>
        </section>
      )}

      {browsing && packs.length > 0 && (
        <section className="sec">
          <div className="sechead"><h2>Seasonal care packs</h2></div>
          <div className="collgrid">
            {packs.map((x, i) => (
              <a key={x.handle} href={`/?collection=${x.handle}`} className="collbox">
                <b>{x.eyebrow}</b><small>{x.note}</small>
                <span className="four">{(packItems[i]?.items || []).slice(0, 4).map((pr) => <span key={pr.handle}>{pr.image && <img src={pr.image} alt="" loading="lazy" />}</span>)}</span>
                <span className="go">Shop now</span>
              </a>
            ))}
          </div>
        </section>
      )}

      {featured.map((c, i) => c.handle !== 'best-sellers' && featuredItems[i]?.items?.length >= 2 && (
        <Rail key={c.handle} title={c.name} href={`/?collection=${c.handle}`} items={featuredItems[i].items} />
      ))}
      {browsing && cheap.length >= 2 && <Rail title={`Under ${rupees(499)}`} items={cheap} />}

      {browsing && routine?.items?.length >= 2 && <Routine title="Skin care in 4 steps" items={routine.items} />}

      {browsing && <RecentlyViewed />}

      {browsing && (
        <section className="sec">
          <h2>How it works</h2>
          <div className="steps">
            <div><Icon name="bag" size={22} /><b>1. Place your order</b>Pay in full, or part now.</div>
            <div><Icon name="box" size={22} /><b>2. We pack it</b>You get an email with tracking.</div>
            <div><Icon name="truck" size={22} /><b>3. Delivery or pickup</b>Courier to your door, or collect.</div>
          </div>
        </section>
      )}

      <section id="all" className="sec">
        <h2>{browsing ? 'More to explore' : heading}</h2>
        {items.length === 0 && <p className="muted">No products found. Try another search or category.</p>}
        <div className="grid">{items.map((p) => <ProductCard key={p.handle} p={p} />)}</div>
        <div className="pager">
          {products.page > 0 && <a href={link(products.page - 1)}>Previous</a>}
          {products.page + 1 < products.totalPages && <a href={link(products.page + 1)}>Next</a>}
        </div>
      </section>

      {browsing && (
        <section className="sec faq">
          <h2>Good to know before you order</h2>
          <details><summary>How do I track my order?</summary><p>We email you the courier name and tracking number when your order ships. You can also open My orders.</p></details>
          <details><summary>Can I pay part online and the rest on delivery?</summary><p>Yes. Choose cash on delivery at checkout. A part of the amount is paid online and the rest in cash when the parcel arrives.</p></details>
          <details><summary>What if my item is damaged or expired?</summary><p>Open your order and choose Return or report a problem within 3 days of delivery. Add photos and, if you can, an unboxing video.</p></details>
        </section>
      )}
    </>
  );
}
