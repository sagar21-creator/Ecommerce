'use client';
import { useEffect, useState } from 'react';
import { adm, when } from '../../../lib/admin';
import { send } from '../../../lib/csrf';
import { rupees } from '../../../lib/format';

const OUTCOME = {
  CONFIRMED: 'Confirmed automatically', AMBIGUOUS: 'Two orders match, check by hand', UTR_MISMATCH: 'Reference differs from the customer\'s, check by hand',
  NO_MATCH: 'No waiting order for this amount', LATE_PAYMENT: 'Paid after the order was cancelled, refund the customer', NOT_CONFIRMED: 'Could not confirm, check by hand', NO_AMOUNT: 'Amount not found in message',
};

export default function Payments() {
  const [q, setQ] = useState(null);
  const [upi, setUpi] = useState({ upiId: '', payeeName: '', cancelWindowHours: 24, cancelFeePercent: 0, cancelFeeMin: 0 });
  const [refunds, setRefunds] = useState(null);
  const [refRef, setRefRef] = useState({});
  const [received, setReceived] = useState({});
  const [stmt, setStmt] = useState(null);
  const [file, setFile] = useState('');
  const [error, setError] = useState('');
  const [note, setNote] = useState('');
  const load = () => Promise.all([adm('GET', '/api/admin/payments/queue'), adm('GET', '/api/admin/payments/settings'), adm('GET', '/api/admin/payments/refunds')])
    .then(([a, b, r]) => { setQ(a); setUpi(b); setRefunds(r); }).catch((e) => setError(e.message));
  useEffect(() => { load(); }, []);

  const act = async (fn, ok) => { setError(''); setNote(''); try { await fn(); if (ok) setNote(ok); await load(); } catch (e) { setError(e.message); } };
  const confirm = (w, extra) => act(() => adm('POST', `/api/admin/payments/${w.orderNo}/confirm`, { receivedAmount: extra?.amount ?? received[w.orderNo], utr: extra?.utr ?? w.utr }), `${w.orderNo} confirmed`);

  async function runStatement(apply) {
    setError(''); setNote('');
    try {
      await fetch('/api/auth/providers');
      const tok = decodeURIComponent(document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)?.[1] || '');
      const res = await fetch('/api/admin/payments/statement?apply=' + apply, { method: 'POST', headers: { 'X-XSRF-TOKEN': tok, 'Content-Type': 'text/plain' }, body: file });
      const d = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(d.detail || 'Could not read the statement.');
      setStmt(d);
      if (apply) { setNote(`${d.confirmed.length} payment(s) confirmed`); load(); }
    } catch (e) { setError(e.message); }
  }
  const readFile = (e) => { const f = e.target.files[0]; if (f) f.text().then((t) => { setFile(t); setStmt(null); }); };

  const saveUpi = (e) => { e.preventDefault(); act(() => adm('PUT', '/api/admin/payments/settings', upi), 'UPI details saved'); };

  return (
    <>
      <h1>Payments</h1>
      <p className="muted">Customers pay by UPI to your UPI ID. Confirm each payment only after you see the money in your bank app. Never confirm from a screenshot.</p>
      {error && <p className="a-error" role="alert">{error}</p>}
      {note && <p className="a-ok">{note}</p>}

      <div className="a-card">
        <h2>Your UPI ID</h2>
        <form onSubmit={saveUpi} className="a-form">
          <label>UPI ID (name@bank), use your business or current account<input value={upi.upiId} onChange={(e) => setUpi({ ...upi, upiId: e.target.value })} placeholder="myshop@okhdfcbank" /></label>
          <label>Name shown in the customer's UPI app<input value={upi.payeeName} onChange={(e) => setUpi({ ...upi, payeeName: e.target.value })} maxLength={60} /></label>
          <h3>Cancellation</h3>
          <label>Customers can cancel a paid order within this many hours (and only before it is packed)<input type="number" min="0" max="720" value={upi.cancelWindowHours} onChange={(e) => setUpi({ ...upi, cancelWindowHours: Number(e.target.value) })} /></label>
          <label>Cancellation charge, percent of the amount paid<input type="number" min="0" max="100" step="0.5" value={upi.cancelFeePercent} onChange={(e) => setUpi({ ...upi, cancelFeePercent: e.target.value })} /></label>
          <label>Minimum cancellation charge in rupees (the larger of the two is kept)<input type="number" min="0" max="10000" value={upi.cancelFeeMin} onChange={(e) => setUpi({ ...upi, cancelFeeMin: e.target.value })} /></label>
          <p className="muted small">Unpaid orders can always be cancelled free. When you cancel an order yourself, the customer gets everything back. This text is shown on the policy and help pages, so have your CA read it.</p>
          <button>Save</button>
        </form>
        {!upi.upiId && <p className="a-error">UPI payment is switched off until you enter a UPI ID.</p>}
      </div>

      <h2>Refunds to send</h2>
      {!refunds ? <p>Loading…</p> : refunds.length === 0 ? <p className="muted">No refunds are waiting.</p> : refunds.map((r) => (
        <div className="a-card" key={r.id}>
          {r.kind === 'CHECK' ? <p><b>{r.orderNo}</b> · {r.customer} · {r.phone} · was cancelled while a payment reference was waiting. Check your bank for <b>{rupees(r.amount)}</b>. If it arrived, send it back by UPI, then tick this off. If not, just tick it off.</p> : <p><b>{r.orderNo}</b> · {r.customer} · {r.phone} · send <b>{rupees(r.amount)}</b> by UPI {Number(r.fee) > 0 && <span className="muted">(charge kept {rupees(r.fee)})</span>} <span className="muted small">{r.kind === 'RETURN' ? 'approved return' : r.cancelledBy === 'SHOP' ? 'cancelled by you' : 'cancelled by customer'}</span></p>}
          <p className="a-row">
            <input aria-label={`Refund reference for ${r.orderNo}`} placeholder="Your UPI reference (optional)" maxLength={40} value={refRef[r.id] || ''} onChange={(e) => setRefRef({ ...refRef, [r.id]: e.target.value })} />
            <button onClick={() => act(() => adm('POST', `/api/admin/payments/refunds/${r.id}/done`, { reference: refRef[r.id] || '' }), `${r.orderNo} marked as refunded`)}>{r.kind === 'CHECK' ? 'Done' : 'I have sent it'}</button>
          </p>
        </div>
      ))}

      <h2>Waiting for payment</h2>
      {!q ? <p>Loading…</p> : q.waiting.length === 0 ? <p className="muted">No orders are waiting.</p> : q.waiting.map((w) => (
        <div className="a-card" key={w.orderNo}>
          <p><b>{w.orderNo}</b> · {w.customer} · <b>{rupees(w.expected)}</b> expected</p>
          <p className="muted small">Placed {when(w.createdAt)} · {w.status === 'SUBMITTED' ? `Customer says paid, reference ${w.utr} (${when(w.submittedAt)})` : 'No reference yet'}</p>
          <p className="a-row">
            <input aria-label={`Amount received for ${w.orderNo}`} placeholder="Amount you received" inputMode="decimal" value={received[w.orderNo] || ''} onChange={(e) => setReceived({ ...received, [w.orderNo]: e.target.value })} />
            <button onClick={() => confirm(w)}>Confirm paid</button>
            {w.status === 'SUBMITTED' && <button className="ghost" onClick={() => act(() => adm('POST', `/api/admin/payments/${w.orderNo}/reject`), `${w.orderNo}: customer can enter the reference again`)}>Money not received</button>}
          </p>
        </div>
      ))}

      <div className="a-card">
        <h2>Match a bank statement</h2>
        <p className="muted">Download your statement from the bank as CSV or text and choose it here. It is read in your browser and sent to this shop only. Exact matches (same reference and amount) can be confirmed in one click.</p>
        <input type="file" accept=".csv,.txt,text/csv,text/plain" onChange={readFile} />
        <p className="a-row"><button disabled={!file} onClick={() => runStatement(false)}>Check matches</button>
          <button disabled={!stmt || !stmt.matches.some((m) => m.kind === 'EXACT')} onClick={() => runStatement(true)}>Confirm exact matches</button></p>
        {stmt && (stmt.matches.length === 0 ? <p className="muted">No waiting order matches this statement.</p> : stmt.matches.map((m) => (
          <p key={m.orderNo} className="a-row"><b>{m.orderNo}</b> {rupees(m.amount)} {m.utr && `· ${m.utr}`} · {m.kind === 'EXACT' ? 'reference and amount match' : 'amount matches only'}
            {m.kind !== 'EXACT' && !stmt.confirmed.includes(m.orderNo) && <button className="ghost" onClick={() => confirm({ orderNo: m.orderNo, utr: m.utr }, { amount: m.amount, utr: m.utr })}>Confirm</button>}
            {stmt.confirmed.includes(m.orderNo) && ' · confirmed'}</p>
        )))}
      </div>

      <h2>Bank alerts</h2>
      <p className="muted">Credit messages forwarded from your bank. Setup steps are in docs/UPI-ALERTS.md. Only the amount and reference are kept.</p>
      {q && (q.alerts.length === 0 ? <p className="muted">None received yet.</p> : q.alerts.map((a, i) => (
        <p key={i} className="a-row"><b>{a.amount ? rupees(a.amount) : '—'}</b> {a.utr && `· ${a.utr}`} · {a.orderNo || ''} · {OUTCOME[a.outcome] || a.outcome} <span className="muted small">{when(a.receivedAt)}</span></p>
      )))}
    </>
  );
}
