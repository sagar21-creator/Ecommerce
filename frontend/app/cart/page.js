'use client';
import { useState } from 'react';
import { rupees } from '../../lib/format';
import { useCart } from '../../components/CartProvider';

export default function Cart() {
  const { cart, busy, setQty, remove, coupon, removeCoupon } = useCart();
  const [code, setCode] = useState('');
  const [error, setError] = useState('');

  if (!cart) return <p className="muted">Loading…</p>;
  if (cart.lines.length === 0) {
    return (
      <div className="empty">
        <h1>Your cart is empty</h1>
        <p className="muted">Add something you like and it will show up here.</p>
        <a className="btn inline" href="/">Start shopping</a>
      </div>
    );
  }

  const mrpTotal = cart.lines.reduce((s, l) => s + Number(l.mrp) * Math.min(l.quantity, l.stock), 0);
  const itemTotal = Number(cart.subtotal);
  const coupons = Number(cart.discount);
  const saved = mrpTotal - itemTotal + coupons;
  const progress = Math.min(100, Math.round((Number(cart.total) / Number(cart.freeShippingAbove)) * 100));
  const toFree = Number(cart.amountToFreeShipping);

  async function apply(e) {
    e.preventDefault();
    const message = await coupon(code);
    setError(message || '');
    if (!message) setCode('');
  }

  return (
    <div className="cartpage">
      <h1>Cart <span className="muted">({cart.itemCount} {cart.itemCount === 1 ? 'item' : 'items'})</span></h1>

      <div className="cartmain">
        <div className="card free">
          <p>{toFree > 0 ? <>Add <strong>{rupees(toFree)}</strong> more for free delivery</> : <strong>You get free delivery</strong>}</p>
          <div className="bar"><i style={{ width: `${progress}%` }} /></div>
        </div>

        {saved > 0 && <p className="saving">You save {rupees(saved)} on this order</p>}

        <div className="card lines">
          {cart.lines.map((l) => (
            <div className="line" key={l.variantId}>
              <a href={`/products/${l.handle}`} className="thumb">{l.image ? <img src={l.image} alt="" /> : <b>{l.title[0]}</b>}</a>
              <div className="info">
                <a href={`/products/${l.handle}`}><strong>{l.title}</strong></a>
                {Object.keys(l.options).length > 0 && <span className="muted">{Object.values(l.options).join(' / ')}</span>}
                {l.issue && <small className="bad">{l.issue}</small>}
                <span className="prices"><strong>{rupees(l.price)}</strong> <s>{rupees(l.mrp)}</s></span>
              </div>
              <div className="lineend">
                <div className="stepper" role="group" aria-label={`Quantity of ${l.title}`}>
                  <button aria-label="Remove one" disabled={busy} onClick={() => setQty(l.variantId, l.quantity - 1)}>−</button>
                  <span>{l.quantity}</span>
                  <button aria-label="Add one" disabled={busy || l.quantity >= Math.min(10, l.stock)} onClick={() => setQty(l.variantId, l.quantity + 1)}>+</button>
                </div>
                <strong>{rupees(l.lineTotal)}</strong>
                <button className="link" disabled={busy} onClick={() => remove(l.variantId)}>Remove</button>
              </div>
            </div>
          ))}
        </div>

        <div className="card">
          {cart.couponCode && coupons > 0 ? (
            <p className="row okrow"><span>Coupon <b>{cart.couponCode}</b> applied</span><button className="link" onClick={removeCoupon}>Remove</button></p>
          ) : (
            <form className="coupon" onSubmit={apply}>
              <input value={code} onChange={(e) => { setCode(e.target.value); setError(''); }} placeholder="Have a coupon code?" aria-label="Coupon code" maxLength={30} />
              <button disabled={busy || !code.trim()}>Apply</button>
            </form>
          )}
          {error && <p className="err" role="alert">{error}</p>}
          {cart.couponCode && cart.couponMessage && (
            <p className="err">{cart.couponCode}: {cart.couponMessage} <button className="link" onClick={removeCoupon}>Remove</button></p>
          )}
        </div>
      </div>

      <aside className="card bill">
        <h2>Bill details</h2>
        <p className="row"><span>Item total</span><span>{mrpTotal > itemTotal && <s>{rupees(mrpTotal)}</s>} {rupees(itemTotal)}</span></p>
        {coupons > 0 && <p className="row save"><span>Coupon discount</span><span>− {rupees(coupons)}</span></p>}
        <p className="row"><span>Delivery fee</span><span>{toFree > 0 ? 'Added at checkout' : 'Free'}</span></p>
        <p className="row big"><span>To pay</span><span>{rupees(cart.total)}</span></p>
        <p className="muted small">Delivery is free for pickup orders and above {rupees(cart.freeShippingAbove)}.</p>
        <a className="btn desktop-only" href="/checkout">Proceed to checkout</a>
        <p className="policy">Returns are accepted only for items that arrive damaged, expired or not as shown. Record an unboxing video when you open the parcel.</p>
      </aside>

      <div className="paybar">
        <div><small>To pay</small><strong>{rupees(cart.total)}</strong></div>
        <a className="btn inline" href="/checkout">Proceed to checkout</a>
      </div>
    </div>
  );
}
