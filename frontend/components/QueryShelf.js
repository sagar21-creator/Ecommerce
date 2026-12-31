/**
 * A row of tiles that each open a search ("niacinamide", "serum under 499"). The tiles come from the backend, which builds them
 * from the shop's own product data and leaves out any that would find nothing.
 */
import { guideForQuery } from '../lib/ingredients';

export default function QueryShelf({ id, title, sub, entries = [], kind = 'round' }) {
  if (entries.length < 2) return null;
  return (
    <section className="sec" aria-labelledby={id}>
      <div className="sechead"><div><h2 id={id}>{title}</h2>{sub && <p>{sub}</p>}</div></div>
      <div className={`qshelf ${kind}`}>
        {entries.map((t, i) => (
          <a key={t.q} href={kind === 'round' && id === 'h-ing' && guideForQuery(t.q) ? `/ingredients/${guideForQuery(t.q)}` : `/?q=${encodeURIComponent(t.q)}`} className={`qt t${i % 5}`}>
            <span className="qpic">{t.image ? <img src={t.image} alt="" loading="lazy" /> : <b>{t.label[0]}</b>}</span>
            <strong>{t.label}</strong>
            <small>{t.count} {t.count === 1 ? 'product' : 'products'}</small>
          </a>
        ))}
      </div>
    </section>
  );
}
