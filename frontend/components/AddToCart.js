'use client';
import { useCart } from './CartProvider';

export default function AddToCart({ variantId, inStock }) {
  const { qtyOf, add, setQty, busy } = useCart();
  const q = qtyOf(variantId);
  return (
    <div className="buy">
      {!inStock ? <button disabled>Out of stock</button>
        : q === 0 ? <button disabled={busy} onClick={() => add(variantId)}>{busy ? 'Adding…' : 'Add to cart'}</button>
        : (
          <div className="buyrow">
            <div className="stepper big" role="group" aria-label="Quantity">
              <button aria-label="Remove one" disabled={busy} onClick={() => setQty(variantId, q - 1)}>−</button>
              <span key={q} className="q" aria-live="polite">{q}</span>
              <button aria-label="Add one" disabled={busy || q >= 10} onClick={() => setQty(variantId, q + 1)}>+</button>
            </div>
            <a className="btn" href="/cart">View cart</a>
          </div>
        )}
    </div>
  );
}
