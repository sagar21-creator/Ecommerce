import { rupees } from '../lib/format';
import QuickAdd from './QuickAdd';

export default function ProductCard({ p }) {
  const href = `/products/${p.handle}`;
  return (
    <article className="pcard">
      <div className="media">
        <a href={href} className="pic" aria-label={p.title}>
          {p.image ? <img src={p.image} alt="" loading="lazy" /> : <b>{p.title[0]}</b>}
          {p.discountPercent > 0 && <span className="off">{p.discountPercent}% OFF</span>}
        </a>
        <div className="addslot">
          <QuickAdd variantId={p.variantId} inStock={p.inStock} variantCount={p.variantCount} handle={p.handle} />
        </div>
      </div>
      <a href={href} className="meta">
        <span className="prices"><strong>{rupees(p.price)}</strong> <s>{rupees(p.mrp)}</s></span>
        <span className="name">{p.title}</span>
      </a>
    </article>
  );
}
