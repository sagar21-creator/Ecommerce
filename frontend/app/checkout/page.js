'use client';
import { useEffect, useRef, useState } from 'react';
import { useRouter } from 'next/navigation';
import { rupees } from '../../lib/format';
import { send } from '../../lib/csrf';
import { read, write, remove } from '../../lib/storage';
import { useCart } from '../../components/CartProvider';

const EMPTY = { name: '', email: '', phone: '', line1: '', line2: '', city: '', state: '', pinCode: '' };
const DAY = 24 * 60 * 60 * 1000;

const cleanPhone = (s) => {
  let d = s.replace(/\D/g, '');
  if (d.length === 12 && d.startsWith('91')) d = d.slice(2);
  if (d.length === 11 && d.startsWith('0')) d = d.slice(1);
  return d;
};

function validate(v, delivery, states, accepted) {
  const e = {};
  if (!v.name.trim()) e['contact.name'] = 'Required';
  if (!/^\S+@\S+\.\S+$/.test(v.email.trim())) e['contact.email'] = 'Enter a valid email address';
  if (!/^[6-9][0-9]{9}$/.test(cleanPhone(v.phone))) e['contact.phone'] = 'Enter a 10 digit mobile number';
  if (delivery === 'COURIER') {
    if (!v.line1.trim()) e['address.line1'] = 'Required';
    if (!v.city.trim()) e['address.city'] = 'Required';
    if (!v.state.trim() && !states.length) e['address.state'] = 'Required';
    if (!/^[1-9][0-9]{5}$/.test(v.pinCode.trim())) e['address.pinCode'] = 'Enter a 6 digit PIN code';
  }
  if (!accepted) e.acceptTerms = 'Please accept to continue';
  return e;
}

function Field({ id, label, error, children }) {
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      {children}
      {error && <span id={`${id}-err`} className="field-err" role="alert">{error}</span>}
    </div>
  );
}

export default function Checkout() {
  const router = useRouter();
  const { reload } = useCart();
  const formRef = useRef(null);
  const [cart, setCart] = useState(null);
  const [opt, setOpt] = useState(null);
  const [v, setV] = useState(EMPTY);
  const [ready, setReady] = useState(false);
  const [delivery, setDelivery] = useState('COURIER');
  const [payment, setPayment] = useState('ONLINE');
  const [accepted, setAccepted] = useState(false);
  const [errors, setErrors] = useState({});
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [refresh, setRefresh] = useState(0);
  const [saved, setSaved] = useState([]);
  const [saveIt, setSaveIt] = useState(false);

  // Start from the saved draft (this tab only) and the customer's last choices; fill name and email from the account.
  useEffect(() => {
    const prefs = read('local', 'checkoutPrefs', {});
    if (prefs.delivery) setDelivery(prefs.delivery);
    if (prefs.payment) setPayment(prefs.payment);
    const draft = read('session', 'checkoutDraft', {});
    setV((x) => ({ ...x, ...draft }));
    fetch('/api/auth/me').then((r) => (r.ok ? r.json() : null)).then((me) => {
      if (me) setV((x) => ({ ...x, name: x.name || me.name, email: x.email || me.email }));
    }).catch(() => {}).finally(() => setReady(true));
    fetch('/api/account/addresses').then((r) => (r.ok ? r.json() : [])).then(setSaved).catch(() => {});
    fetch('/api/cart').then((r) => r.json()).then((c) => (c.lines.length ? setCart(c) : router.replace('/cart')))
      .catch(() => setError('Could not load your cart. Try again.'));
  }, [router]);

  useEffect(() => { if (ready) write('session', 'checkoutDraft', v); }, [v, ready]);

  useEffect(() => {
    if (!cart) return;
    fetch(`/api/checkout/options?delivery=${delivery}`).then(async (r) => {
      const data = await r.json();
      if (r.ok) setOpt(data); else setError(data.detail || 'Could not load delivery options.');
    }).catch(() => setError('Could not reach the server. Try again.'));
  }, [cart, delivery, refresh]);

  useEffect(() => { if (opt && !opt.cod.available) setPayment('ONLINE'); }, [opt]);
  useEffect(() => { if (opt && !v.state && opt.allowedStates.length) setV((x) => ({ ...x, state: opt.allowedStates[0] })); }, [opt]);

  const pickSaved = (id) => {
    const a = saved.find((x) => String(x.id) === id);
    if (a) setV((x) => ({ ...x, name: x.name || a.recipient, phone: a.phone, line1: a.line1, line2: a.line2 || '', city: a.city, state: a.state, pinCode: a.pinCode }));
    setErrors({});
  };
  const set = (k) => (e) => { setV((x) => ({ ...x, [k]: e.target.value })); setErrors((x) => ({ ...x, [k]: undefined })); };
  const states = opt?.allowedStates || [];
  const field = (key, name) => ({
    id: key, name: key, value: v[key], onChange: set(key),
    'aria-invalid': !!errors[name], 'aria-describedby': errors[name] ? `${key}-err` : undefined,
  });

  function focusFirst(errs) {
    const first = Object.keys(errs)[0];
    const el = first && formRef.current?.querySelector(`[data-err="${first}"]`);
    if (el) setTimeout(() => el.focus(), 0);   // after the error messages have rendered
  }

  async function place(e) {
    e.preventDefault();
    const errs = validate(v, delivery, states, accepted);
    setErrors(errs);
    setError('');
    if (Object.keys(errs).length) { setError('Please check the highlighted fields.'); focusFirst(errs); return; }

    let key = read('session', 'checkoutKey');
    if (!key) { key = crypto.randomUUID(); write('session', 'checkoutKey', key); }   // a retry or double tap reuses it
    setBusy(true);
    try {
      const res = await send('/api/checkout', 'POST', {
        contact: { name: v.name.trim(), email: v.email.trim(), phone: cleanPhone(v.phone) },
        delivery,
        address: delivery === 'COURIER'
          ? { line1: v.line1.trim(), line2: v.line2.trim(), city: v.city.trim(), state: v.state.trim(), pinCode: v.pinCode.trim() } : null,
        payment,
        expectedTotal: opt.totals.total,
        acceptTerms: accepted,
      }, { 'Idempotency-Key': key });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) {
        if (data.errors) { setErrors(data.errors); focusFirst(data.errors); }
        if (res.status === 409) { remove('session', 'checkoutKey'); setRefresh((n) => n + 1); }   // nothing was placed: next try gets a fresh key, and totals reload
        setError(data.detail || 'Could not place the order. Please try again.');
        return;
      }
      remove('session', 'checkoutDraft');
      remove('session', 'checkoutKey');
      write('local', 'checkoutPrefs', { delivery, payment }, 90 * DAY);
      if (saveIt && delivery === 'COURIER') {
        // best effort: signed-in customers only, and the order is already placed whatever happens here
        send('/api/account/addresses', 'POST', { recipient: v.name.trim(), phone: cleanPhone(v.phone), line1: v.line1.trim(), line2: v.line2.trim(),
          city: v.city.trim(), state: v.state.trim(), pinCode: v.pinCode.trim(), isDefault: false }).catch(() => {});
      }
      reload();   // the cart is empty now
      router.push(`/orders/${data.orderNo}?t=${encodeURIComponent(data.accessToken)}`);
    } catch {
      setError('Could not reach the server. Your order was not placed twice. Try again.');
    } finally {
      setBusy(false);
    }
  }

  if (!cart) return <p>{error || 'Loading…'}</p>;
  const t = opt?.totals;

  return (
    <form className="checkout" onSubmit={place} noValidate ref={formRef}>
      <h1>Checkout</h1>
      {error && <p role="alert" className="banner">{error}</p>}

      <section>
        <h2>Contact</h2>
        <Field id="name" label="Full name" error={errors['contact.name']}>
          <input {...field('name', 'contact.name')} data-err="contact.name" autoComplete="name" maxLength={100} />
        </Field>
        <Field id="email" label="Email" error={errors['contact.email']}>
          <input {...field('email', 'contact.email')} data-err="contact.email" type="email" inputMode="email" autoComplete="email" />
        </Field>
        <Field id="phone" label="Mobile number" error={errors['contact.phone']}>
          <input {...field('phone', 'contact.phone')} data-err="contact.phone" type="tel" inputMode="numeric" autoComplete="tel-national" placeholder="10 digits" />
        </Field>
      </section>

      <section>
        <h2>Delivery</h2>
        <label className="choice"><input type="radio" name="delivery" checked={delivery === 'COURIER'} onChange={() => setDelivery('COURIER')} /> Courier to my address</label>
        <label className="choice"><input type="radio" name="delivery" checked={delivery === 'PICKUP'} onChange={() => setDelivery('PICKUP')} /> Pick up from the shop (free)</label>
        {delivery === 'COURIER' ? (
          <>
            {saved.length > 0 && (
              <Field id="saved" label="Use a saved address">
                <select id="saved" defaultValue="" onChange={(e) => pickSaved(e.target.value)}>
                  <option value="">Choose…</option>
                  {saved.map((a) => <option key={a.id} value={a.id}>{a.recipient}, {a.line1}, {a.city} {a.pinCode}</option>)}
                </select>
              </Field>
            )}
            <Field id="line1" label="House no, building, street" error={errors['address.line1']}>
              <input {...field('line1', 'address.line1')} data-err="address.line1" autoComplete="address-line1" maxLength={200} />
            </Field>
            <Field id="line2" label="Area, landmark (optional)">
              <input {...field('line2', 'address.line2')} autoComplete="address-line2" maxLength={200} />
            </Field>
            <div className="two">
              <Field id="pinCode" label="PIN code" error={errors['address.pinCode']}>
                <input {...field('pinCode', 'address.pinCode')} data-err="address.pinCode" inputMode="numeric" maxLength={6} autoComplete="postal-code" />
              </Field>
              <Field id="city" label="City" error={errors['address.city']}>
                <input {...field('city', 'address.city')} data-err="address.city" autoComplete="address-level2" maxLength={80} />
              </Field>
            </div>
            <Field id="state" label="State" error={errors['address.state']}>
              {states.length > 0 ? (
                <select {...field('state', 'address.state')}>{states.map((s) => <option key={s}>{s}</option>)}</select>
              ) : (
                <input {...field('state', 'address.state')} data-err="address.state" autoComplete="address-level1" maxLength={80} />
              )}
            </Field>
            {saved.length >= 0 && <label className="choice"><input type="checkbox" checked={saveIt} onChange={(e) => setSaveIt(e.target.checked)} /> Save this address for next time (signed-in customers)</label>}
            {states.length > 0 && <p className="muted">We currently deliver only in {states.join(', ')}.</p>}
          </>
        ) : (
          <p className="muted">Pickup address: {opt?.pickupAddress}. You get a pickup code after payment.</p>
        )}
      </section>

      <section>
        <h2>Payment</h2>
        <label className="choice"><input type="radio" name="payment" checked={payment === 'ONLINE'} onChange={() => setPayment('ONLINE')} /> Pay full amount online{t && ` (${rupees(t.total)})`}</label>
        {opt?.cod.available && (
          <label className="choice">
            <input type="radio" name="payment" checked={payment === 'PARTIAL_COD'} onChange={() => setPayment('PARTIAL_COD')} />
            Pay {rupees(opt.cod.payNow)} now, {rupees(opt.cod.payOnDelivery)} cash on delivery
          </label>
        )}
        <p className="muted">After you place the order you pay by UPI (QR code or any UPI app). Your order is confirmed once we see the payment.</p>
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
        <label className="choice">
          <input type="checkbox" checked={accepted} data-err="acceptTerms" aria-invalid={!!errors.acceptTerms}
            onChange={(e) => { setAccepted(e.target.checked); setErrors((x) => ({ ...x, acceptTerms: undefined })); }} />
          I accept the terms, privacy policy and return policy
        </label>
        {errors.acceptTerms && <span className="field-err" role="alert">{errors.acceptTerms}</span>}
        <button className="wide desktop-only" disabled={busy || !opt}>{busy ? 'Placing order…' : 'Place order'}</button>
      </aside>

      <div className="placebar">
        <div><small>Total</small><strong>{t ? rupees(t.total) : '…'}</strong></div>
        <button disabled={busy || !opt}>{busy ? 'Placing order…' : 'Place order'}</button>
      </div>
    </form>
  );
}
