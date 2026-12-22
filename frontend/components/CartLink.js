'use client';
import { useEffect, useState } from 'react';

export default function CartLink({ className }) {
  const [count, setCount] = useState(0);
  useEffect(() => {
    fetch('/api/cart').then((r) => (r.ok ? r.json() : null)).then((c) => c && setCount(c.itemCount)).catch(() => {});
    const update = (e) => setCount(e.detail.itemCount);
    window.addEventListener('cart:changed', update);
    return () => window.removeEventListener('cart:changed', update);
  }, []);
  return (
    <a href="/cart" className={className}>
      Cart{count > 0 && <b className="badge" aria-label={`${count} items`}>{count}</b>}
    </a>
  );
}
