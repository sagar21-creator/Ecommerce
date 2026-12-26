'use client';
import { Icon } from './Icons';
import { useCart } from './CartProvider';

export default function HeaderCart() {
  const { cart } = useCart();
  const n = cart?.itemCount || 0;
  return (
    <a href="/cart" className="hcart" aria-label={`Cart, ${n} items`}>
      <span className="ico"><Icon name="bag" size={24} />{n > 0 && <b key={n} className="badge">{n}</b>}</span>
      <span className="hlabel">Cart</span>
    </a>
  );
}
