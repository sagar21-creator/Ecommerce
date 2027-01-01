'use client';
import { use, useEffect, useState } from 'react';
import { adm, when, STATUS_LABEL } from '../../../../lib/admin';
import { rupees } from '../../../../lib/format';

const ACTION = {
  PLACED: 'Mark payment received', PACKED: 'Mark packed', SHIPPED: 'Mark shipped', READY_FOR_PICKUP: 'Ready for pickup',
  DELIVERED: 'Mark delivered', CANCELLED: 'Cancel order', RETURNED: 'Mark returned',
};

export default function OrderPage({ params }) {
  const { orderNo } = use(params);
  const [o, setO] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [courier, setCourier] = useState('');
  const [tracking, setTracking] = useState('');
  const [confirm, setConfirm] = useState('');

  useEffect(() => { adm('GET', `/api/admin/orders/${orderNo}`).then(setO).catch((e) => setError(e.message)); }, [orderNo]);

  async function move(status) {
    if (status === 'CANCELLED' && confirm !== 'CANCELLED') { setConfirm('CANCELLED'); return; }
    setBusy(true); setError(''); setConfirm('');
    try { setO(await adm('POST', `/api/admin/orders/${orderNo}/status`, { status, courier, trackingNo: tracking })); }
    catch (e) { setError(e.message); }
    finally { setBusy(false); }
  }

  if (!o) return error ? <p className="a-error">{error}</p> : <p className="muted">Loading…</p>;
  const a = o.address;
  return (
    <>
      <div className="a-head"><h1>{o.row.orderNo}</h1><span><a className="a-btn light small" href={`/admin/orders/${orderNo}/slip`}>Packing slip</a> <span className={`pill ${o.row.status}`}>{STATUS_LABEL[o.row.status]}</span></span></div>
      {error && <p className="a-error" role="alert">{error}</p>}
      <div className="a-two">
        <div className="a-card">
          <h2>Items</h2>
          <table className="a-table"><tbody>
            {o.lines.map((l) => <tr key={l.sku}><td>{l.title}<br /><span className="muted small">{l.sku}</span></td><td className="num">{l.quantity} × {rupees(l.unitPrice)}</td><td className="num">{rupees(l.quantity * l.unitPrice)}</td></tr>)}
            <tr><td colSpan="2">Subtotal</td><td className="num">{rupees(o.subtotal)}</td></tr>
            {Number(o.discount) > 0 && <tr><td colSpan="2">Discount {o.couponCode && `(${o.couponCode})`}</td><td className="num">−{rupees(o.discount)}</td></tr>}
            <tr><td colSpan="2">Delivery</td><td className="num">{Number(o.shippingFee) ? rupees(o.shippingFee) : 'Free'}</td></tr>
            <tr><td colSpan="2"><b>Total</b></td><td className="num"><b>{rupees(o.row.total)}</b></td></tr>
            {Number(o.row.codAmount) > 0 && <tr><td colSpan="2">Collect on delivery</td><td className="num"><b>{rupees(o.row.codAmount)}</b></td></tr>}
          </tbody></table>
        </div>
        <div className="a-card">
          <h2>Customer</h2>
          <div><b>{o.row.contactName}</b><br />{o.phone}<br />{o.email}</div>
          {o.row.deliveryType === 'PICKUP' ? <p>Pickup from the shop. Code: <b>{o.pickupCode}</b></p> : a && (
            <p>{[a.line1, a.line2, a.city, a.state].filter(Boolean).join(', ')} {a.pinCode}</p>
          )}
          {o.courier && <p>Courier: <b>{o.courier}</b>, tracking <b>{o.trackingNo}</b></p>}
          <p className="muted small">Placed {when(o.row.createdAt)}</p>
        </div>
      </div>
      {o.status === 'PENDING_PAYMENT' && <p className="a-card">This order is not paid. It is released when the owner confirms the payment in <a href="/admin/payments">Payments</a>.</p>}
      {o.next.length > 0 && (
        <div className="a-card">
          <h2>Update order</h2>
          {o.next.includes('SHIPPED') && (
            <div className="a-row a-form">
              <label>Courier<input value={courier} onChange={(e) => setCourier(e.target.value)} placeholder="e.g. DTDC" /></label>
              <label>Tracking number<input value={tracking} onChange={(e) => setTracking(e.target.value)} /></label>
            </div>
          )}
          <div className="a-actions">
            {o.next.map((s) => (
              <button key={s} disabled={busy} className={`a-btn${s === 'CANCELLED' ? ' danger' : ''}`} onClick={() => move(s)}>
                {s === 'CANCELLED' && confirm === 'CANCELLED' ? 'Tap again to cancel and restock' : ACTION[s]}
              </button>
            ))}
          </div>
        </div>
      )}
    </>
  );
}
