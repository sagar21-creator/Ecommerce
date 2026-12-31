'use client';
import { useState } from 'react';
import { useCart } from './CartProvider';
import { rupees } from '../lib/format';

/** This product plus up to two others, with one total and one button. Tick or untick the extras. */
export default function Bundle({ current, items, basis }) {
  const { add, busy } = useCart();
  const [on, setOn] = useState(() => new Set(items.map((p) => p.handle)));
  const [done, setDone] = useState(false);
  const picked = items.filter((p) => on.has(p.handle));
  const all = [current, ...picked];
  const total = all.reduce((a, p) => a + Number(p.price), 0);
  const mrp = all.reduce((a, p) => a + Number(p.mrp), 0);
  const toggle = (h) => { setDone(false); setOn((s) => { const n = new Set(s); n.has(h) ? n.delete(h) : n.add(h); return n; }); };

  async function addAll() {
    for (const p of all) await add(p.variantId);
    setDone(true);
  }
  return (
    <section className="sec bundle">
      <div className="sechead"><div><h2>{basis === 'orders' ? 'Bought together' : 'Pairs well with'}</h2>
        <p>{basis === 'orders' ? 'Customers often order these in the same parcel' : 'Other products from the shop to add to this one'}</p></div></div>
      <ul className="bitems">
        <li className="bcur"><span className="rpic">{current.image && <img src={current.image} alt="" />}</span><span className="rname">This item</span></li>
        {items.map((p) => (
          <li key={p.handle} className={on.has(p.handle) ? '' : 'off'}>
            <label>
              <input type="checkbox" checked={on.has(p.handle)} onChange={() => toggle(p.handle)} aria-label={`Include ${p.title}`} />
              <a href={`/products/${p.handle}`} className="rpic" tabIndex={-1}>{p.image && <img src={p.image} alt="" loading="lazy" />}</a>
              <span className="bname"><a href={`/products/${p.handle}`}>{p.title}</a><b>{rupees(p.price)}</b></span>
            </label>
          </li>
        ))}
      </ul>
      <div className="rbar">
        <div><span className="muted small">Total for {all.length} {all.length === 1 ? 'item' : 'items'}</span><br /><strong>{rupees(total)}</strong> {mrp > total && <s>{rupees(mrp)}</s>}</div>
        {done ? <a className="btn" href="/cart">Added. View cart</a>
          : <button disabled={busy || picked.length === 0} onClick={addAll}>{picked.length ? `Add ${all.length} to cart` : 'Tick an item to add'}</button>}
      </div>
    </section>
  );
}
