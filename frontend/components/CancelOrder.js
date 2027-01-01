'use client';
import { useEffect, useState } from 'react';
import { rupees } from '../lib/format';
import { send } from '../lib/csrf';

/** Cancel button with the rules spelled out: until when, what is charged, what comes back. */
export default function CancelOrder({ orderNo, token, onDone }) {
  const [info, setInfo] = useState(null);
  const [sure, setSure] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const headers = token ? { 'X-Order-Token': token } : {};

  useEffect(() => {
    fetch(`/api/orders/${orderNo}/cancel`, { headers }).then((r) => (r.ok ? r.json() : null)).then(setInfo).catch(() => {});
  }, [orderNo, token]);

  if (!info) return null;
  if (!info.canCancel) return info.reason ? <p className="muted small">{info.reason}</p> : null;

  const paid = Number(info.paid) > 0;
  async function go() {
    setBusy(true); setError('');
    try {
      const res = await send(`/api/orders/${orderNo}/cancel`, 'POST', null, headers);
      if (!res.ok) { const d = await res.json().catch(() => ({})); throw new Error(d.detail || 'Could not cancel this order.'); }
      onDone?.();
    } catch (e) { setError(e.message); setBusy(false); }
  }

  return (
    <div className="summary cancelbox">
      <h2>Cancel this order</h2>
      {paid ? (
        <p className="muted">
          You can cancel until {new Date(info.until).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' })}, if it is not packed by then.
          {Number(info.fee) > 0 ? <> A cancellation charge of <strong>{rupees(info.fee)}</strong> applies. </> : ' There is no cancellation charge. '}
          <strong>{rupees(info.refund)}</strong> is sent back to you by UPI, usually within a few working days.
        </p>
      ) : <p className="muted">This order is not paid yet, so cancelling is free.</p>}
      {error && <p role="alert" className="err">{error}</p>}
      {!sure ? <button className="ghost" onClick={() => setSure(true)}>Cancel order</button> : (
        <p className="a-row"><button disabled={busy} onClick={go}>Yes, cancel my order</button> <button className="ghost" disabled={busy} onClick={() => setSure(false)}>Keep it</button></p>
      )}
    </div>
  );
}
