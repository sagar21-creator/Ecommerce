'use client';
import { usePathname } from 'next/navigation';
import { useCart } from './CartProvider';
import { rupees } from '../lib/format';

/** Floating bar at the bottom: appears once something is in the cart. */
export default function CartBar() {
  const { cart } = useCart();
  const path = usePathname();
  if (!cart || cart.itemCount === 0 || /^\/(cart|checkout|orders|account)/.test(path)) return null;
  return (
    <a href="/cart" className="cartbar">
      <span><b key={cart.itemCount}>{cart.itemCount} {cart.itemCount === 1 ? 'item' : 'items'}</b><small>{rupees(cart.total)}</small></span>
      <span className="go">View cart ›</span>
    </a>
  );
}
