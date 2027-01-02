'use client';
import { useEffect, useState } from 'react';
import { useParams } from 'next/navigation';
import { rupees } from '../../../lib/format';
import { send } from '../../../lib/csrf';
import UpiPay from '../../../components/UpiPay';
import CancelOrder from '../../../components/CancelOrder';
import OrderProgress from '../../../components/OrderProgress';

const REASONS = { DAMAGED: 'Damaged', EXPIRED: 'Expired', NOT_AS_SHOWN: 'Not as shown on the site', WRONG_ITEM: 'Wrong item sent' };
const RSTATUS = { OPEN: 'Waiting for review', APPROVED: 'Approved', REJECTED: 'Not approved', REFUNDED: 'Refund approved' };

function ReturnForm({ o, token, onDone }) {
  const [pick, setPick] = useState({});
  const [files, setFiles] = useState([]);
  const [note, setNote] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const items = o.items.filter((i) => i.returnable > 0);
  const set = (id, patch) => setPick((p) => ({ ...p, [id]: { quantity: 1, reason: 'DAMAGED', ...p[id], ...patch } }));
  const chosen = Object.entries(pick).filter(([, v]) => v.on);

  async function add(e) {
    const list = [...e.target.files];
    e.target.value = '';
    setBusy(true); setError('');
    try {
      for (const f of list) {
        const form = new FormData(); form.append('file', f);
        const t = decodeURIComponent(document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)?.[1] || '');
        const res = await fetch(`/api/orders/${o.orderNo}/returns/evidence`, { method: 'POST', body: form, headers: { 'X-XSRF-TOKEN': t, ...(token ? { 'X-Order-Token': token } : {}) } });
        const data = await res.json().catch(() => ({}));
        if (!res.ok) throw new Error(data.detail || 'Could not upload this file.');
        setFiles((x) => [...x, { name: data.name, label: f.name }]);
      }
    } catch (err) { setError(err.message); } finally { setBusy(false); }
  }

  async function submit(e) {
    e.preventDefault();
    if (!chosen.length) { setError('Choose at least one item.'); return; }
    setBusy(true); setError('');
    try {
      const res = await send(`/api/orders/${o.orderNo}/returns`, 'POST', {
        items: chosen.map(([id, v]) => ({ orderItemId: Number(id), quantity: Number(v.quantity), reason: v.reason })),
        note, evidence: files.map((f) => f.name),
      }, token ? { 'X-Order-Token': token } : {});
      if (!res.ok) { const d = await res.json().catch(() => ({})); throw new Error(d.detail || 'Could not send your request.'); }
      onDone();
    } catch (err) { setError(err.message); setBusy(false); }
  }

  return (
    <form className="summary retform" onSubmit={submit}>
      <h2>Return or report a problem</h2>
      <p className="muted">Returns are accepted for damaged, expired or not-as-shown items, until {new Date(o.returnDeadline).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' })}. A video of you opening the parcel helps us decide faster.</p>
      {items.map((i) => (
        <div className="retitem" key={i.id}>
          <label><input type="checkbox" checked={!!pick[i.id]?.on} onChange={(e) => set(i.id, { on: e.target.checked })} /> {i.title}</label>
          {pick[i.id]?.on && (
            <div className="retopts">
              <select aria-label="Reason" value={pick[i.id].reason} onChange={(e) => set(i.id, { reason: e.target.value })}>
                {Object.entries(REASONS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
              </select>
              {i.returnable > 1 && (
                <select aria-label="Quantity" value={pick[i.id].quantity} onChange={(e) => set(i.id, { quantity: e.target.value })}>
                  {Array.from({ length: i.returnable }, (_, n) => n + 1).map((n) => <option key={n} value={n}>Qty {n}</option>)}
                </select>
              )}
            </div>
          )}
        </div>
      ))}
      <textarea placeholder="What went wrong? (optional)" maxLength={500} value={note} onChange={(e) => setNote(e.target.value)} rows={3} />
      <label className="retfile">Add photos or a video (up to 6 files)
        <input type="file" accept="image/jpeg,image/png,image/webp,video/mp4,video/webm,video/quicktime" multiple onChange={add} disabled={busy || files.length >= 6} />
      </label>
      {files.map((f) => <p className="muted" key={f.name}>✓ {f.label}</p>)}
      {error && <p role="alert" className="err">{error}</p>}
      <button disabled={busy}>Send request</button>
    </form>
  );
}

export default function Order() {
  const { orderNo } = useParams();
  const [o, setO] = useState(null);
  const [error, setError] = useState('');
  const [token, setToken] = useState(null);
  const [version, setVersion] = useState(0);

  useEffect(() => {
    // The link token travels in the address, so there is nothing to keep in browser storage.
    const token = new URLSearchParams(window.location.search).get('t');
    setToken(token);
    fetch(`/api/orders/${orderNo}`, { headers: token ? { 'X-Order-Token': token } : {} })
      .then(async (r) => (r.ok ? setO(await r.json()) : setError('We could not find this order. Sign in, or use the full link you were given after ordering.')))
      .catch(() => setError('Could not reach the server. Try again.'));
  }, [orderNo, version]);

  if (error) return <p role="alert" className="err">{error}</p>;
  if (!o) return <p>Loading…</p>;
  const waiting = o.status === 'PENDING_PAYMENT';

  return (
    <div className="order">
      <h1>Order {o.orderNo}</h1>
      <OrderProgress status={o.status} delivery={o.delivery} />
      {waiting && <UpiPay orderNo={o.orderNo} token={token} onPaid={() => setVersion((v) => v + 1)} />}
      {o.courier && (
        <div className="summary"><h2>Tracking</h2>
          <p>Courier: <strong>{o.courier}</strong><br />Tracking number: <strong>{o.trackingNo}</strong></p>
          {o.trackingUrl && <p><a className="btn inline" href={o.trackingUrl} target="_blank" rel="noopener noreferrer">Track your parcel</a></p>}
        </div>
      )}
      <div className="lines">
        {o.items.map((i) => (
          <div className="line plain" key={i.sku}>
            <div><strong>{i.title}</strong><br /><span className="muted">Qty {i.quantity} × {rupees(i.unitPrice)}</span></div>
            <strong>{rupees(i.unitPrice * i.quantity)}</strong>
          </div>
        ))}
      </div>
      <div className="summary">
        <p className="row"><span>Subtotal</span><span>{rupees(o.subtotal)}</span></p>
        {Number(o.discount) > 0 && <p className="row save"><span>Discount</span><span>− {rupees(o.discount)}</span></p>}
        <p className="row"><span>Delivery</span><span>{Number(o.shippingFee) > 0 ? rupees(o.shippingFee) : 'Free'}</span></p>
        <p className="row big"><span>Total</span><span>{rupees(o.total)}</span></p>
        {Number(o.payOnDelivery) > 0 && <p className="row"><span>Pay online</span><span>{rupees(o.payNow)}</span></p>}
        {Number(o.payOnDelivery) > 0 && <p className="row"><span>Cash on delivery</span><span>{rupees(o.payOnDelivery)}</span></p>}
      </div>
      {o.delivery === 'PICKUP' ? (
        <div className="summary"><h2>Pickup</h2><p>{o.pickupAddress}</p>
          {o.pickupCode ? <p>Show this code: <strong className="code">{o.pickupCode}</strong></p> : <p className="muted">Your pickup code appears after payment.</p>}</div>
      ) : (
        <div className="summary"><h2>Delivery address</h2>
          <p>{o.address.recipient}, {o.address.phone}<br />{o.address.line1}{o.address.line2 ? ', ' + o.address.line2 : ''}<br />{o.address.city}, {o.address.state} {o.address.pinCode}</p></div>
      )}
      {o.returns.length > 0 && (
        <div className="summary"><h2>Your return requests</h2>
          {o.returns.map((r, k) => (
            <p key={k}><strong>{r.title}</strong> × {r.quantity} · {REASONS[r.reason]}<br />
              <span className="muted">{RSTATUS[r.status]}{r.adminNote ? ` · ${r.adminNote}` : ''}</span></p>
          ))}
        </div>
      )}
      {(o.status === 'PENDING_PAYMENT' || o.status === 'PLACED') && <CancelOrder orderNo={o.orderNo} token={token} onDone={() => setVersion((v) => v + 1)} />}
      {o.canReturn && <ReturnForm o={o} token={token} onDone={() => setVersion((v) => v + 1)} />}
    </div>
  );
}
