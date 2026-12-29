'use client';
import { useEffect, useRef, useState } from 'react';
import { rupees } from '../lib/format';
import { useCart } from './CartProvider';
import { remember } from '../lib/wishlist';
import WishButton from './WishButton';
import { Icon } from './Icons';

/** Add to cart, Buy now, wishlist and share. Also remembers the product for "Recently viewed". */
export default function BuyBox({ variantId, inStock, handle, title, price, mrp }) {
  const box = useRef(null);
  const [stuck, setStuck] = useState(false);
  const { qtyOf, add, setQty, busy } = useCart();
  const q = qtyOf(variantId);
  useEffect(() => { remember(handle); }, [handle]);
  useEffect(() => {
    if (!box.current || !('IntersectionObserver' in window)) return;
    const io = new IntersectionObserver(([e]) => setStuck(!e.isIntersecting && e.boundingClientRect.top < 130), { threshold: 0, rootMargin: '-120px 0px 0px 0px' });
    io.observe(box.current);
    return () => io.disconnect();
  }, []);

  async function buyNow() {
    if (q === 0) await add(variantId);
    window.location.href = '/cart';
  }
  async function share() {
    const data = { title, url: window.location.href };
    try { if (navigator.share) await navigator.share(data); else await navigator.clipboard.writeText(data.url); } catch { /* cancelled */ }
  }

  return (
    <>
    <div className="buy" ref={box}>
      {!inStock ? <button disabled>Out of stock</button> : (
        <>
          {q === 0 ? (
            <button className="ghost" disabled={busy} onClick={() => add(variantId)}>{busy ? 'Adding…' : 'Add to cart'}</button>
          ) : (
            <div className="stepper big" role="group" aria-label="Quantity">
              <button aria-label="Remove one" disabled={busy} onClick={() => setQty(variantId, q - 1)}>−</button>
              <span key={q} aria-live="polite">{q}</span>
              <button aria-label="Add one" disabled={busy || q >= 10} onClick={() => setQty(variantId, q + 1)}>+</button>
            </div>
          )}
          <button disabled={busy} onClick={buyNow}>Buy now</button>
        </>
      )}
      <WishButton handle={handle} className="sharebtn wishp" />
      <button className="sharebtn" aria-label="Share" onClick={share}><Icon name="share" size={18} /></button>
    </div>
    {inStock && (
      <div className={`stickybuy${stuck ? ' show' : ''}`} aria-hidden={!stuck}>
        <div><strong>{rupees(price)}</strong>{mrp > price && <s>{rupees(mrp)}</s>}<span className="small muted">{title}</span></div>
        {q === 0 ? <button tabIndex={stuck ? 0 : -1} disabled={busy} onClick={() => add(variantId)}>Add to cart</button>
          : <a className="btn" tabIndex={stuck ? 0 : -1} href="/cart">View cart ({q})</a>}
      </div>
    )}
    </>
  );
}
