import { rupees } from '../lib/format';
import QuickAdd from './QuickAdd';

export default function ProductCard({ p }) {
  const href = `/products/${p.handle}`;
  return (
    <article className="pcard">
      <a href={href} className="pic" aria-label={p.title}>
        {p.image ? <img src={p.image} alt="" loading="lazy" /> : <b>{p.title[0]}</b>}
      </a>
      <a href={href} className="meta">
        {p.brand && <span className="brand">{p.brand}</span>}
        <span className="name">{p.title}</span>
        <span className="prices">
          <strong>{rupees(p.price)}</strong>
          {Number(p.mrp) > Number(p.price) && <s>{rupees(p.mrp)}</s>}
          {p.discountPercent > 0 && <em className="pct">{p.discountPercent}% off</em>}
        </span>
      </a>
      <div className="addslot">
        <QuickAdd variantId={p.variantId} inStock={p.inStock} variantCount={p.variantCount} handle={p.handle} />
      </div>
    </article>
  );
}
