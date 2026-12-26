'use client';
import { useCart } from './CartProvider';

/** The ADD button on a product card. It turns into a quantity stepper once the item is in the cart. */
export default function QuickAdd({ variantId, inStock, variantCount, handle }) {
  const { qtyOf, add, setQty, busy } = useCart();
  const q = qtyOf(variantId);
  if (!inStock) return <span className="oos">Out of stock</span>;
  if (variantCount > 1) return <a className="add" href={`/products/${handle}`}>Select options</a>;
  if (q === 0) return <button className="add" disabled={busy} onClick={() => add(variantId)}>Add to bag</button>;
  return (
    <div className="stepper" role="group" aria-label="Quantity">
      <button aria-label="Remove one" disabled={busy} onClick={() => setQty(variantId, q - 1)}>−</button>
      <span key={q} className="q" aria-live="polite">{q}</span>
      <button aria-label="Add one" disabled={busy || q >= 10} onClick={() => setQty(variantId, q + 1)}>+</button>
    </div>
  );
}
