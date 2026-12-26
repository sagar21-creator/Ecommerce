'use client';
import { useEffect, useState } from 'react';
import { useCart } from './CartProvider';
import { rupees } from '../lib/format';

/** Thin bar under the header that rotates a few shop messages. */
export default function PromoStrip() {
  const { cart } = useCart();
  const above = cart?.freeShippingAbove;
  const messages = [
    `${above ? `Free delivery above ${rupees(above)}` : 'Free delivery on bigger orders'} · Free pickup from the shop`,
    'Pay part now and the rest on delivery',
    'Returns for damaged, expired or not-as-shown items',
  ];
  const [i, setI] = useState(0);
  useEffect(() => {
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    const t = setInterval(() => setI((n) => (n + 1) % 3), 4000);
    return () => clearInterval(t);
  }, []);
  return <div className="promo" aria-live="off"><span key={i} className="swap">{messages[i]}</span></div>;
}
