'use client';
import { useEffect, useState } from 'react';
import { rupees } from '../lib/format';
import { send } from '../lib/csrf';

/** Pay by UPI: QR code and app link, then the customer sends the bank reference. The shop confirms the money. */
export default function UpiPay({ orderNo, token, onPaid }) {
  const [info, setInfo] = useState(null);
  const [qr, setQr] = useState('');
  const [utr, setUtr] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [copied, setCopied] = useState(false);
  const headers = token ? { 'X-Order-Token': token } : {};

  const load = () => fetch(`/api/orders/${orderNo}/upi`, { headers })
    .then((r) => (r.ok ? r.json() : null)).then((d) => { if (d) { setInfo(d); if (d.orderStatus !== 'PENDING_PAYMENT') onPaid?.(); } }).catch(() => {});

  useEffect(() => { load(); const t = setInterval(load, 15000); return () => clearInterval(t); }, [orderNo, token]);

  useEffect(() => {
    if (!info?.link) return;
    import('qrcode').then((m) => m.default.toString(info.link, { type: 'svg', margin: 1, width: 220 })).then(setQr).catch(() => {});
  }, [info?.link]);

  if (!info) return null;
  if (!info.enabled) {
    return <div className="summary"><h2>Payment</h2><p>Online payment is not switched on yet. We will contact you about this order.</p></div>;
  }
  const sent = info.paymentStatus === 'SUBMITTED';

  async function submit(e) {
    e.preventDefault();
    setBusy(true); setError('');
    try {
      const res = await send(`/api/orders/${orderNo}/upi/reference`, 'POST', { utr }, headers);
      if (!res.ok) { const d = await res.json().catch(() => ({})); throw new Error(d.detail || 'Could not save this reference.'); }
      await load();
    } catch (err) { setError(err.message); } finally { setBusy(false); }
  }

  async function copy() {
    try { await navigator.clipboard.writeText(info.upiId); setCopied(true); setTimeout(() => setCopied(false), 1500); } catch {}
  }

  return (
    <div className="summary upipay">
      <h2>Pay {rupees(info.amount)} by UPI</h2>
      {!sent && (
        <>
          <p className="muted">Pay exactly this amount. It is a few paise below your total on purpose, so we can match your payment to your order.</p>
          <div className="upibox">
            {qr ? <div className="upiqr" role="img" aria-label="UPI QR code" dangerouslySetInnerHTML={{ __html: qr }} /> : <div className="upiqr" />}
            <div>
              <p className="muted small">Scan with any UPI app, or pay to</p>
              <p><strong>{info.upiId}</strong> <button type="button" className="ghost small" onClick={copy}>{copied ? 'Copied' : 'Copy'}</button></p>
              <p className="muted small">{info.payeeName}</p>
              <a className="btn inline upiapp" href={info.link}>Open UPI app</a>
            </div>
          </div>
        </>
      )}
      {sent ? (
        <p className="notice ok">We have your payment reference ({info.utr}). We are checking it now. This page updates by itself, and you will get an email once it is confirmed.</p>
      ) : (
        <form onSubmit={submit} className="upiref">
          <label htmlFor="utr">After paying, enter the 12 digit reference (UTR) from your UPI app</label>
          <input id="utr" inputMode="numeric" autoComplete="off" placeholder="123456789012" maxLength={14} value={utr} onChange={(e) => setUtr(e.target.value.replace(/[^0-9 ]/g, ''))} />
          {error && <p role="alert" className="err">{error}</p>}
          <button disabled={busy || utr.replace(/\s/g, '').length !== 12}>I have paid</button>
          <p className="muted small">Unpaid orders are cancelled after 30 minutes. Only pay the amount shown, to the UPI ID shown.</p>
        </form>
      )}
    </div>
  );
}
