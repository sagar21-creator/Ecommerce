'use client';
import { useEffect, useState } from 'react';
import { rupees } from '../../lib/format';
import { applyCoupon, removeCoupon, removeItem, setQuantity } from '../../lib/cart';

export default function Cart() {
  const [cart, setCart] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [code, setCode] = useState('');

  useEffect(() => {
    fetch('/api/cart').then((r) => r.json()).then(setCart).catch(() => setError('Could not load your cart. Try again.'));
  }, []);

  async function run(action, after) {
    setBusy(true);
    setError('');
    try {
      setCart(await action());
      after?.();
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }

  if (!cart) return <p>{error || 'Loading…'}</p>;
  if (cart.lines.length === 0) {
    return (
      <div className="empty">
        <h1>Your cart is empty</h1>
        <a className="btn inline" href="/">Continue shopping</a>
      </div>
    );
  }
  const progress = Math.min(100, Math.round((Number(cart.total) / Number(cart.freeShippingAbove)) * 100));

  return (
    <div className="cartpage">
      <h1>Your cart</h1>
      {error && <p role="alert" className="err">{error}</p>}
      <div className="lines">
        {cart.lines.map((l) => (
          <div className="line" key={l.variantId}>
            <a href={`/products/${l.handle}`} className="thumb">{l.image ? <img src={l.image} alt="" /> : <b>{l.title[0]}</b>}</a>
            <div className="info">
              <a href={`/products/${l.handle}`}><strong>{l.title}</strong></a>
              {Object.keys(l.options).length > 0 && <span className="muted">{Object.values(l.options).join(' / ')}</span>}
              <span>{rupees(l.price)} <s>{rupees(l.mrp)}</s></span>
              {l.issue && <small>{l.issue}</small>}
              <div className="qty">
                <button aria-label="Fewer" disabled={busy} onClick={() => run(() => setQuantity(l.variantId, l.quantity - 1))}>−</button>
                <span>{l.quantity}</span>
                <button aria-label="More" disabled={busy || l.quantity >= Math.min(10, l.stock)} onClick={() => run(() => setQuantity(l.variantId, l.quantity + 1))}>+</button>
                <button className="link" disabled={busy} onClick={() => run(() => removeItem(l.variantId))}>Remove</button>
              </div>
            </div>
            <strong>{rupees(l.lineTotal)}</strong>
          </div>
        ))}
      </div>

      <aside className="summary">
        <div className="free">
          <p>{Number(cart.amountToFreeShipping) > 0 ? `Add ${rupees(cart.amountToFreeShipping)} more for free delivery` : 'You get free delivery'}</p>
          <div className="bar"><i style={{ width: `${progress}%` }} /></div>
        </div>
        {cart.couponCode && Number(cart.discount) > 0 ? (
          <p className="row">Coupon <b>{cart.couponCode}</b> <button className="link" onClick={() => run(removeCoupon)}>Remove</button></p>
        ) : (
          <form className="coupon" onSubmit={(e) => { e.preventDefault(); run(() => applyCoupon(code), () => setCode('')); }}>
            <input value={code} onChange={(e) => setCode(e.target.value)} placeholder="Coupon code" aria-label="Coupon code" maxLength={30} />
            <button disabled={busy || !code.trim()}>Apply</button>
          </form>
        )}
        {cart.couponCode && cart.couponMessage && (
          <p className="err">{cart.couponCode}: {cart.couponMessage} <button className="link" onClick={() => run(removeCoupon)}>Remove</button></p>
        )}
        <p className="row"><span>Subtotal</span><span>{rupees(cart.subtotal)}</span></p>
        {Number(cart.discount) > 0 && <p className="row save"><span>Discount</span><span>− {rupees(cart.discount)}</span></p>}
        <p className="row big"><span>Total</span><span>{rupees(cart.total)}</span></p>
        <p className="muted">Delivery charges are added at checkout.</p>
        <button className="wide" disabled>Checkout (next step)</button>
      </aside>
    </div>
  );
}
