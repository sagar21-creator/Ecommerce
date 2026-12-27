'use client';
import { useEffect, useState } from 'react';
import { rupees } from '../../../lib/format';

const LABEL = { PENDING_PAYMENT: 'Waiting for payment', PLACED: 'Confirmed', PACKED: 'Packed', SHIPPED: 'Shipped', READY_FOR_PICKUP: 'Ready for pickup',
  DELIVERED: 'Delivered', CANCELLED: 'Cancelled', RETURNED: 'Returned' };

export default function MyOrders() {
  const [rows, setRows] = useState(null);
  const [error, setError] = useState('');
  useEffect(() => {
    fetch('/api/account/orders').then(async (r) => {
      if (r.status === 401) { window.location.replace('/account'); return; }
      if (!r.ok) throw new Error();
      setRows(await r.json());
    }).catch(() => setError('Could not load your orders. Try again.'));
  }, []);

  return (
    <div className="auth" style={{ maxWidth: 640 }}>
      <h1>My orders</h1>
      {error && <p role="alert" className="err">{error}</p>}
      {rows && rows.length === 0 && <p>No orders yet. <a href="/">Start shopping</a></p>}
      <div style={{ display: 'grid', gap: 10 }}>
        {rows?.map((o) => (
          <a key={o.orderNo} href={`/orders/${o.orderNo}`} className="summary" style={{ display: 'grid', gap: 4 }}>
            <span style={{ display: 'flex', justifyContent: 'space-between', gap: 8 }}><strong>{o.orderNo}</strong><span>{LABEL[o.status] || o.status}</span></span>
            <span>{o.firstItem}{o.items > 1 ? ` and ${o.items - 1} more` : ''}</span>
            <span className="muted">{new Date(o.createdAt).toLocaleDateString('en-IN', { dateStyle: 'medium' })} · {rupees(o.total)}</span>
          </a>
        ))}
      </div>
    </div>
  );
}
