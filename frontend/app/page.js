import { api, rupees } from '../lib/api';

export default async function Home({ searchParams }) {
  const { q = '', category = '', page = '0' } = await searchParams;
  const query = new URLSearchParams({ q, category, page });
  const [categories, products] = await Promise.all([api('/api/categories'), api(`/api/products?${query}`)]);
  const link = (p) => `/?${new URLSearchParams({ q, category, page: p })}`;

  return (
    <>
      <div className="circles" id="categories">
        <a href="/" className={category === '' ? 'on' : ''}><i>★</i>All</a>
        {categories.map((c) => (
          <a key={c.handle} href={`/?category=${c.handle}`} className={category === c.handle ? 'on' : ''}>
            <i>{c.name[0]}</i>{c.name}
          </a>
        ))}
      </div>
      {!q && !category && (
        <section className="hero">
          <p>Sample store</p>
          <h1>Small things that sort out your day</h1>
        </section>
      )}
      <h2>{q ? `Results for "${q}"` : 'Products'}</h2>
      {products.items.length === 0 && <p>No products found. Try another search.</p>}
      <div className="grid">
        {products.items.map((p) => (
          <a key={p.handle} href={`/products/${p.handle}`} className="card">
            <div className="pic">{p.image ? <img src={p.image} alt={p.title} loading="lazy" /> : <b>{p.title[0]}</b>}</div>
            <h3>{p.title}</h3>
            <div><strong>{rupees(p.price)}</strong> <s>{rupees(p.mrp)}</s> <em>{p.discountPercent}% off</em></div>
            {!p.inStock && <small>Out of stock</small>}
          </a>
        ))}
      </div>
      <div className="pager">
        {products.page > 0 && <a href={link(products.page - 1)}>Previous</a>}
        {products.page + 1 < products.totalPages && <a href={link(products.page + 1)}>Next</a>}
      </div>
    </>
  );
}
