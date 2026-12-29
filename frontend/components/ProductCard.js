import { rupees } from '../lib/format';
import QuickAdd from './QuickAdd';
import WishButton from './WishButton';

export default function ProductCard({ p }) {
  const href = `/products/${p.handle}`;
  return (
    <article className="pcard">
      <WishButton handle={p.handle} />
      <a href={href} className="pic" aria-label={p.title}>
        {p.discountPercent > 0 && <span className="off">{p.discountPercent}% OFF</span>}
        {p.image ? <img src={p.image} alt="" loading="lazy" /> : <b>{p.title[0]}</b>}
      </a>
      <a href={href} className="meta">
        {p.brand && <span className="brand">{p.brand}</span>}
        <span className="name">{p.title}</span>
        <span className="prices"><strong>{rupees(p.price)}</strong>{Number(p.mrp) > Number(p.price) && <s>{rupees(p.mrp)}</s>}</span>
      </a>
      <div className="addslot">
        <QuickAdd variantId={p.variantId} inStock={p.inStock} variantCount={p.variantCount} handle={p.handle} />
      </div>
    </article>
  );
}
