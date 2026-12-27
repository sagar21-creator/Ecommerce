'use client';
import { useEffect, useState } from 'react';
import { adm, when, STATUS_LABEL } from '../../../lib/admin';
import { rupees } from '../../../lib/format';

export default function Orders() {
  const [status, setStatus] = useState('');
  const [q, setQ] = useState('');
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    const s = new URLSearchParams(location.search).get('status');
    if (s) setStatus(s);
  }, []);
  useEffect(() => {
    const t = setTimeout(() => {
      adm('GET', `/api/admin/orders?${new URLSearchParams({ status, q, page })}`).then((d) => { setData(d); setError(''); }).catch((e) => setError(e.message));
    }, 250);
    return () => clearTimeout(t);
  }, [status, q, page]);

  return (
    <>
      <div className="a-head"><h1>Orders</h1>
        <div className="a-filters">
          <input type="search" placeholder="Order no, name or phone" value={q} onChange={(e) => { setQ(e.target.value); setPage(0); }} aria-label="Search orders" />
          <select value={status} onChange={(e) => { setStatus(e.target.value); setPage(0); }} aria-label="Filter by status">
            <option value="">All statuses</option>
            {Object.entries(STATUS_LABEL).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </div>
      </div>
      {error && <p className="a-error">{error}</p>}
      <div className="a-card a-wrap">
        <table className="a-table">
          <thead><tr><th>Order</th><th>Customer</th><th>Delivery</th><th>Status</th><th className="num">Items</th><th className="num">Total</th><th className="num">Pay on delivery</th></tr></thead>
          <tbody>
            {data?.items.map((o) => (
              <tr key={o.orderNo}>
                <td><a href={`/admin/orders/${o.orderNo}`}><b>{o.orderNo}</b></a><br /><span className="muted small">{when(o.createdAt)}</span></td>
                <td>{o.contactName}</td><td>{o.deliveryType === 'PICKUP' ? 'Pickup' : 'Courier'}</td>
                <td><span className={`pill ${o.status}`}>{STATUS_LABEL[o.status]}</span></td>
                <td className="num">{o.items}</td><td className="num">{rupees(o.total)}</td><td className="num">{Number(o.codAmount) > 0 ? rupees(o.codAmount) : '–'}</td>
              </tr>
            ))}
            {data && data.items.length === 0 && <tr><td colSpan="7" className="muted">No orders match.</td></tr>}
          </tbody>
        </table>
      </div>
      <div className="a-actions">
        <button className="a-btn light small" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
        <button className="a-btn light small" disabled={!data?.hasNext} onClick={() => setPage(page + 1)}>Next</button>
      </div>
    </>
  );
}
