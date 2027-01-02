'use client';
import { useEffect, useState } from 'react';
import { adm, when } from '../../../lib/admin';

const LABEL = {
  ORDER_STATUS: 'Changed an order', RETURN_DECISION: 'Decided a return', STAFF_ADDED: 'Added staff', STAFF_REMOVED: 'Removed staff',
  SETTINGS_CHANGED: 'Changed shop settings', REVIEW_APPROVED: 'Approved a review', REVIEW_REJECTED: 'Hid a review', REVIEW_PENDING: 'Moved a review back',
  UPI_SETTINGS_CHANGED: 'Changed payment or cancellation settings', PAYMENT_CONFIRMED: 'Payment confirmed', PAYMENT_REJECTED: 'Payment not received',
  REFUND_SENT: 'Marked a refund as sent',
};

function detail(a) {
  try {
    const d = JSON.parse(a.details || '{}');
    if (a.action === 'ORDER_STATUS') return `${d.orderNo}: ${d.from} to ${d.to}`;
    if (a.action === 'RETURN_DECISION') return `Order ${d.orderNo}: ${d.status}${d.refund && d.refund !== 'null' ? `, refund ₹${d.refund}` : ''}`;
    if (a.action.startsWith('STAFF')) return d.email;
    if (a.action === 'PAYMENT_CONFIRMED') return `${d.orderNo}: ₹${d.amount} (${{ ALERT: 'bank alert', STATEMENT: 'bank statement', MANUAL: 'by hand' }[d.via] || d.via})`;
    if (a.action === 'PAYMENT_REJECTED') return d.orderNo;
    if (a.action === 'REFUND_SENT') return d.reference ? `Reference ${d.reference}` : 'No reference entered';
    if (a.action === 'UPI_SETTINGS_CHANGED') return `UPI ${d.upiId || 'not set'} · cancel within ${d.cancelWindowHours}h · charge ${d.cancelFeePercent}% (min ₹${d.cancelFeeMin})`;
    if (a.action === 'SETTINGS_CHANGED') return 'Delivery or cash-on-delivery rules';
    if (a.entityId) return `#${a.entityId}`;
  } catch { /* show nothing */ }
  return '';
}

export default function Activity() {
  const [rows, setRows] = useState(null);
  const [error, setError] = useState('');
  useEffect(() => { adm('GET', '/api/admin/activity?limit=200').then(setRows).catch((e) => setError(e.message)); }, []);
  return (
    <>
      <h1>Activity</h1>
      <p className="muted">The last changes made in the admin panel, newest first. Use it to see who changed what.</p>
      {error && <p className="a-error" role="alert">{error}</p>}
      {!rows ? <p>Loading…</p> : rows.length === 0 ? <p className="muted">Nothing yet.</p> : (
        <div className="a-card" style={{ overflowX: 'auto' }}>
          <table className="a-table">
            <thead><tr><th>When</th><th>Who</th><th>What</th><th>Details</th></tr></thead>
            <tbody>{rows.map((r) => <tr key={r.id}><td>{when(r.at)}</td><td>{r.who}</td><td>{LABEL[r.action] || r.action}</td><td>{detail(r)}</td></tr>)}</tbody>
          </table>
        </div>
      )}
    </>
  );
}
