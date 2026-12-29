import { rupees } from '../lib/format';
import QuickAdd from './QuickAdd';

/** Compact product row for the "Biggest savings" list. */
export default function DealRow({ p }) {
  const href = `/products/${p.handle}`;
  return (
    <article className="drow">
      <a href={href} className="pic" aria-label={p.title}>{p.image ? <img src={p.image} alt="" loading="lazy" /> : <b>{p.title[0]}</b>}</a>
      <a href={href} className="meta">
        {p.brand && <span className="brand">{p.brand}</span>}
        <span className="name">{p.title}</span>
        <span className="prices"><strong>{rupees(p.price)}</strong><s>{rupees(p.mrp)}</s><em>{p.discountPercent}% off</em></span>
      </a>
      <QuickAdd variantId={p.variantId} inStock={p.inStock} variantCount={p.variantCount} handle={p.handle} />
    </article>
  );
}
