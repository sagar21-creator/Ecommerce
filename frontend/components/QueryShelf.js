import { api } from '../lib/api';

/**
 * A row of tiles that each open a search ("niacinamide", "serum under 499"). A tile whose search finds nothing is left out,
 * so the shelf only shows what the shop really sells.
 */
export default async function QueryShelf({ id, title, sub, entries, kind = 'round' }) {
  const found = await Promise.all(entries.map(async (e) => {
    try {
      const r = await api(`/api/products?q=${encodeURIComponent(e.q)}`);
      const first = r?.items?.find((p) => p.image);
      return r?.items?.length ? { ...e, image: first?.image, many: r.totalPages > 1 ? '12+' : String(r.items.length) } : null;
    } catch { return null; }
  }));
  const tiles = found.filter(Boolean);
  if (tiles.length < 2) return null;
  return (
    <section className="sec" aria-labelledby={id}>
      <div className="sechead"><div><h2 id={id}>{title}</h2>{sub && <p>{sub}</p>}</div></div>
      <div className={`qshelf ${kind}`}>
        {tiles.map((t, i) => (
          <a key={t.q} href={`/?q=${encodeURIComponent(t.q)}`} className={`qt t${i % 5}`}>
            <span className="qpic">{t.image ? <img src={t.image} alt="" loading="lazy" /> : <b>{t.label[0]}</b>}</span>
            <strong>{t.label}</strong>
            <small>{t.many} {t.many === '1' ? 'product' : 'products'}</small>
          </a>
        ))}
      </div>
    </section>
  );
}
