'use client';
import { Icon } from './Icons';
import { useCart } from './CartProvider';

export default function HeaderCart() {
  const { cart } = useCart();
  const n = cart?.itemCount || 0;
  return (
    <a href="/cart" className="hcart" aria-label={`Cart, ${n} items`}>
      <Icon name="bag" size={20} />Cart{n > 0 && <b className="badge">{n}</b>}
    </a>
  );
}
