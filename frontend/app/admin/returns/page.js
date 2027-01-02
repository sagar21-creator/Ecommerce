'use client';
import { useEffect, useState } from 'react';
import { adm, when } from '../../../lib/admin';
import { rupees } from '../../../lib/format';

const REASON = { DAMAGED: 'Damaged', EXPIRED: 'Expired', NOT_AS_SHOWN: 'Not as shown', WRONG_ITEM: 'Wrong item' };
const LABEL = { OPEN: 'New', APPROVED: 'Approved', REJECTED: 'Rejected', REFUNDED: 'Refund approved' };
const REFUND_STATE = { QUEUED: 'waiting in Payments → Refunds to send', SENT: 'sent' };
const isVideo = (n) => /\.(mp4|webm|mov)$/.test(n);

function Card({ r, reload, setError }) {
  const [note, setNote] = useState(r.adminNote || '');
  const [restock, setRestock] = useState(false);
  const [amount, setAmount] = useState('');
  const [busy, setBusy] = useState(false);
  const open = r.status === 'OPEN' || r.status === 'APPROVED';

  async function decide(status) {
    setBusy(true); setError('');
    try {
      await adm('POST', `/api/admin/returns/${r.id}/decide`, { status, adminNote: note, restock, refundAmount: amount === '' ? null : Number(amount) });
      reload();
    } catch (e) { setError(e.message); setBusy(false); }
  }

  return (
    <div className="a-card">
      <h2>{r.title} × {r.quantity}</h2>
      <p><a href={`/admin/orders/${r.orderNo}`}>{r.orderNo}</a> · {r.customer} · {r.phone} · {r.email}<br />
        <span className="muted">{REASON[r.reason]} · {LABEL[r.status]} · {when(r.createdAt)}{r.refundAmount ? ` · refund ${rupees(r.refundAmount)}${r.refundState ? `, ${REFUND_STATE[r.refundState]}` : ''}` : ''}</span></p>
      {r.note && <p>“{r.note}”</p>}
      {r.evidence.length === 0 && <p className="muted">No photo or video was added.</p>}
      <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
        {r.evidence.map((n) => isVideo(n)
          ? <video key={n} src={`/api/admin/returns/file/${n}`} controls preload="metadata" style={{ maxWidth: 260, maxHeight: 200 }} />
          : <a key={n} href={`/api/admin/returns/file/${n}`} target="_blank" rel="noopener noreferrer"><img src={`/api/admin/returns/file/${n}`} alt="Customer photo" style={{ maxWidth: 160, maxHeight: 160 }} /></a>)}
      </div>
      {open && (
        <div className="a-form" style={{ marginTop: 12 }}>
          <label>Note to the customer (optional)<input value={note} maxLength={500} onChange={(e) => setNote(e.target.value)} /></label>
          <div className="a-row">
            <label>Refund amount (₹, blank = full price)<input type="number" min="0.01" step="0.01" value={amount} onChange={(e) => setAmount(e.target.value)} /></label>
            <label><input type="checkbox" checked={restock} onChange={(e) => setRestock(e.target.checked)} /> Put the item back in stock (only if it is sellable)</label>
          </div>
          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
            {r.status === 'OPEN' && <button className="a-btn" disabled={busy} onClick={() => decide('APPROVED')}>Approve</button>}
            <button className="a-btn" disabled={busy} onClick={() => decide('REFUNDED')}>Approve refund</button>
            <button className="a-btn" disabled={busy} onClick={() => decide('REJECTED')}>Reject</button>
          </div>
          <p className="muted">“Approve refund” puts the amount on Payments → Refunds to send and emails the customer that a refund is coming. Pay it from that list and tick it off there. Do not pay it from here as well.</p>
        </div>
      )}
    </div>
  );
}

export default function Returns() {
  const [rows, setRows] = useState(null);
  const [status, setStatus] = useState('');
  const [error, setError] = useState('');
  const load = () => adm('GET', `/api/admin/returns?status=${status}`).then(setRows).catch((e) => setError(e.message));
  useEffect(() => { load(); }, [status]);

  return (
    <>
      <h1>Returns</h1>
      <p><select value={status} onChange={(e) => setStatus(e.target.value)} aria-label="Filter">
        <option value="">All</option><option value="OPEN">New</option><option value="APPROVED">Approved</option>
        <option value="REFUNDED">Refunded</option><option value="REJECTED">Rejected</option>
      </select></p>
      {error && <p className="a-error" role="alert">{error}</p>}
      {rows && rows.length === 0 && <p className="muted">No return requests.</p>}
      {rows?.map((r) => <Card key={r.id} r={r} reload={load} setError={setError} />)}
    </>
  );
}
