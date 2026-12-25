'use client';
import { useCart } from './CartProvider';
import { rupees } from '../lib/format';

export default function PromoStrip() {
  const { cart } = useCart();
  const above = cart?.freeShippingAbove;
  return <div className="promo">{above ? `Free delivery above ${rupees(above)}` : 'Free delivery on bigger orders'} · Free pickup from the shop</div>;
}
