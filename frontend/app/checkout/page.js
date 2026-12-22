'use client';
import { useEffect, useState } from 'react';
import { useRouter } from 'next/navigation';
import { rupees } from '../../lib/format';
import { send } from '../../lib/csrf';

export default function Checkout() {
  const router = useRouter();
  const [cart, setCart] = useState(null);
  const [me, setMe] = useState(null);
  const [delivery, setDelivery] = useState('COURIER');
  const [payment, setPayment] = useState('ONLINE');
  const [opt, setOpt] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    fetch('/api/cart').then((r) => r.json()).then((c) => (c.lines.length ? setCart(c) : router.replace('/cart')))
      .catch(() => setError('Could not load your cart. Try again.'));
    fetch('/api/auth/me').then((r) => (r.ok ? r.json() : null)).then(setMe).catch(() => {});
  }, [router]);

  useEffect(() => {
    if (!cart) return;
    fetch(`/api/checkout/options?delivery=${delivery}`).then(async (r) => {
      const data = await r.json();
      if (r.ok) { setOpt(data); setError(''); } else setError(data.detail || 'Could not load delivery options.');
    }).catch(() => setError('Could not reach the server. Try again.'));
  }, [cart, delivery]);

  useEffect(() => {
    if (opt && !opt.cod.available) setPayment('ONLINE');
  }, [opt]);

  async function place(e) {
    e.preventDefault();
    const f = Object.fromEntries(new FormData(e.target));
    setBusy(true);
    setError('');
    try {
      const res = await send('/api/checkout', 'POST', {
        contact: { name: f.name, email: f.email, phone: f.phone },
        delivery,
        address: delivery === 'COURIER' ? { line1: f.line1, line2: f.line2, city: f.city, state: f.state, pinCode: f.pinCode } : null,
        payment,
        expectedTotal: opt.totals.total,
        acceptTerms: f.acceptTerms === 'on',
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) {
        setError(data.detail === 'Invalid request content.'
          ? 'Please check the form: phone needs 10 digits and the PIN code 6 digits.' : data.detail || 'Could not place the order.');
        return;
      }
      try { sessionStorage.setItem('orderEmail:' + data.orderNo, f.email); } catch {}
      window.dispatchEvent(new CustomEvent('cart:changed', { detail: { itemCount: 0 } }));
      router.push(`/orders/${data.orderNo}`);
    } catch {
      setError('Could not reach the server. Try again.');
    } finally {
      setBusy(false);
    }
  }

  if (!cart) return <p>{error || 'Loading…'}</p>;
  const t = opt?.totals;
  const states = opt?.allowedStates || [];

  return (
    <form className="checkout" onSubmit={place} key={me?.email || 'guest'}>
      <h1>Checkout</h1>
      <section>
        <h2>Contact</h2>
        <input name="name" placeholder="Full name" aria-label="Full name" defaultValue={me?.name} autoComplete="name" required maxLength={100} />
        <input name="email" type="email" placeholder="Email" aria-label="Email" defaultValue={me?.email} autoComplete="email" required />
        <input name="phone" inputMode="numeric" placeholder="Mobile number (10 digits)" aria-label="Mobile number"
          pattern="[6-9][0-9]{9}" title="10 digit mobile number" autoComplete="tel-national" required />
      </section>

      <section>
        <h2>Delivery</h2>
        <label className="choice"><input type="radio" checked={delivery === 'COURIER'} onChange={() => setDelivery('COURIER')} /> Courier to my address</label>
        <label className="choice"><input type="radio" checked={delivery === 'PICKUP'} onChange={() => setDelivery('PICKUP')} /> Pick up from the shop (free)</label>
        {delivery === 'COURIER' ? (
          <>
            <input name="line1" placeholder="House no, building, street" aria-label="Address line 1" autoComplete="address-line1" required maxLength={200} />
            <input name="line2" placeholder="Area, landmark (optional)" aria-label="Address line 2" autoComplete="address-line2" maxLength={200} />
            <input name="city" placeholder="City" aria-label="City" autoComplete="address-level2" required maxLength={80} />
            {states.length > 0 ? (
              <select name="state" aria-label="State" defaultValue={states[0]} required>
                {states.map((s) => <option key={s}>{s}</option>)}
              </select>
            ) : (
              <input name="state" placeholder="State" aria-label="State" autoComplete="address-level1" required maxLength={80} />
            )}
            <input name="pinCode" inputMode="numeric" placeholder="PIN code" aria-label="PIN code" pattern="[1-9][0-9]{5}" title="6 digit PIN code" autoComplete="postal-code" required />
            {states.length > 0 && <p className="muted">We currently deliver only in {states.join(', ')}.</p>}
          </>
        ) : (
          <p className="muted">Pickup address: {opt?.pickupAddress}. You will get a pickup code after payment.</p>
        )}
      </section>

      <section>
        <h2>Payment</h2>
        <label className="choice"><input type="radio" checked={payment === 'ONLINE'} onChange={() => setPayment('ONLINE')} /> Pay full amount online{t && ` (${rupees(t.total)})`}</label>
        {opt?.cod.available && (
          <label className="choice">
            <input type="radio" checked={payment === 'PARTIAL_COD'} onChange={() => setPayment('PARTIAL_COD')} />
            Pay {rupees(opt.cod.payNow)} now, {rupees(opt.cod.payOnDelivery)} cash on delivery
          </label>
        )}
        <p className="muted">Online payment opens after you place the order. It is added in the next step.</p>
      </section>

      <aside className="summary">
        <h2>Order summary</h2>
        {cart.lines.map((l) => <p className="row" key={l.variantId}><span>{l.title} × {Math.min(l.quantity, l.stock)}</span><span>{rupees(l.lineTotal)}</span></p>)}
        {t && (
          <>
            <p className="row"><span>Subtotal</span><span>{rupees(t.subtotal)}</span></p>
            {Number(t.discount) > 0 && <p className="row save"><span>Discount</span><span>− {rupees(t.discount)}</span></p>}
            <p className="row"><span>Delivery</span><span>{Number(t.shipping) > 0 ? rupees(t.shipping) : 'Free'}</span></p>
            <p className="row big"><span>Total</span><span>{rupees(t.total)}</span></p>
          </>
        )}
        <label className="choice"><input type="checkbox" name="acceptTerms" required /> I accept the terms, privacy policy and return policy</label>
        {error && <p role="alert" className="err">{error}</p>}
        <button className="wide" disabled={busy || !opt}>{busy ? 'Placing order…' : 'Place order'}</button>
      </aside>
    </form>
  );
}
