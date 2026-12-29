'use client';
import { useState } from 'react';
import { useCart } from './CartProvider';
import { rupees } from '../lib/format';

const STEPS = ['Cleanse', 'Treat', 'Moisturise', 'Protect'];

/** A skin care routine: one product per step, one total, one button that adds the whole set. */
export default function Routine({ title, items }) {
  const { add, busy } = useCart();
  const [added, setAdded] = useState(false);
  const steps = items.slice(0, 4);
  const buyable = steps.length > 0 && steps.every((p) => p.inStock && p.variantCount === 1);
  const total = steps.reduce((a, p) => a + Number(p.price), 0);
  const mrp = steps.reduce((a, p) => a + Number(p.mrp), 0);

  async function addAll() {
    for (const p of steps) await add(p.variantId);
    setAdded(true);
  }

  return (
    <section className="sec routine">
      <div className="sechead"><div><h2>{title}</h2><p>One product for each step of a simple daily routine</p></div></div>
      <ol className="rsteps">
        {steps.map((p, i) => (
          <li key={p.handle}>
            <span className="rn">{i + 1}</span>
            <a href={`/products/${p.handle}`} className="rpic">{p.image ? <img src={p.image} alt="" loading="lazy" /> : null}</a>
            <a href={`/products/${p.handle}`} className="rtxt"><b>{STEPS[i]}</b><span>{p.brand}</span><span className="rname">{p.title}</span></a>
            <strong>{rupees(p.price)}</strong>
          </li>
        ))}
      </ol>
      <div className="rbar">
        <div><span className="muted small">Set price</span><br /><strong>{rupees(total)}</strong> {mrp > total && <s>{rupees(mrp)}</s>}</div>
        {added ? <a className="btn" href="/cart">Added. View cart</a>
          : <button disabled={!buyable || busy} onClick={addAll}>{buyable ? `Add all ${steps.length} to cart` : 'Not available right now'}</button>}
      </div>
    </section>
  );
}
