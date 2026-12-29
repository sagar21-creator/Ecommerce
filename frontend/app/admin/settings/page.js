'use client';
import { useEffect, useState } from 'react';
import { adm } from '../../../lib/admin';

export default function Settings() {
  const [f, setF] = useState(null);
  const [error, setError] = useState('');
  const [ok, setOk] = useState(false);
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    adm('GET', '/api/admin/settings').then((d) => setF({ ...d, allowedStates: d.allowedStates.join(', ') })).catch((e) => setError(e.message));
  }, []);
  const set = (k, v) => { setOk(false); setF((s) => ({ ...s, [k]: v })); };

  async function save(e) {
    e.preventDefault(); setBusy(true); setError(''); setOk(false);
    try {
      const body = {
        ...f,
        freeShippingAbove: Number(f.freeShippingAbove), shippingFee: Number(f.shippingFee),
        codMinPrepaidPercent: Number(f.codMinPrepaidPercent), codMaxOrder: Number(f.codMaxOrder),
        allowedStates: f.allowedStates.split(',').map((x) => x.trim()).filter(Boolean),
      };
      const d = await adm('PUT', '/api/admin/settings', body);
      setF({ ...d, allowedStates: d.allowedStates.join(', ') }); setOk(true);
    } catch (err) { setError(err.message); } finally { setBusy(false); }
  }

  if (!f) return <>{error ? <p className="a-error" role="alert">{error}</p> : <p>Loading…</p>}</>;
  return (
    <>
      <h1>Shop settings</h1>
      <p className="muted">Delivery and cash-on-delivery rules. Changes apply to new orders within a few seconds. Orders already placed keep the amounts they were charged.</p>
      {error && <p className="a-error" role="alert">{error}</p>}
      {ok && <p className="a-ok" role="status">Saved.</p>}
      <form className="a-card a-form" onSubmit={save}>
        <h2>Delivery</h2>
        <label>Free delivery above (₹)<input type="number" min="0" step="1" value={f.freeShippingAbove} onChange={(e) => set('freeShippingAbove', e.target.value)} required /></label>
        <label>Delivery fee below that (₹)<input type="number" min="0" step="1" value={f.shippingFee} onChange={(e) => set('shippingFee', e.target.value)} required /></label>
        <label>States we courier to<input value={f.allowedStates} onChange={(e) => set('allowedStates', e.target.value)} placeholder="Maharashtra, Gujarat" />
          <span className="muted small">Separate with commas. Leave empty to courier to every state. Customers outside these states can still pick up from the shop.</span></label>
        <label>Pickup address<textarea rows={2} value={f.pickupAddress} onChange={(e) => set('pickupAddress', e.target.value)} required maxLength={300} /></label>
        <h2>Cash on delivery</h2>
        <label className="a-check"><input type="checkbox" checked={f.codEnabled} onChange={(e) => set('codEnabled', e.target.checked)} /> Allow cash on delivery</label>
        <label>Customer pays at least this much online (%)<input type="number" min="0" max="100" value={f.codMinPrepaidPercent} onChange={(e) => set('codMinPrepaidPercent', e.target.value)} required /></label>
        <label>No cash on delivery above this order value (₹)<input type="number" min="0" step="1" value={f.codMaxOrder} onChange={(e) => set('codMaxOrder', e.target.value)} required /></label>
        <button disabled={busy}>{busy ? 'Saving…' : 'Save settings'}</button>
      </form>
    </>
  );
}
