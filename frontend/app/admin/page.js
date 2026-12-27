'use client';
import { useEffect, useState } from 'react';
import { adm, when, STATUS_LABEL } from '../../lib/admin';
import { rupees } from '../../lib/format';

export default function Dashboard() {
  const [d, setD] = useState(null);
  const [error, setError] = useState('');
  useEffect(() => { adm('GET', '/api/admin/dashboard').then(setD).catch((e) => setError(e.message)); }, []);
  if (error) return <p className="a-error">{error}</p>;
  if (!d) return <p className="muted">Loading…</p>;
  return (
    <>
      <h1>Dashboard</h1>
      <div className="a-stats">
        <div className="a-stat"><b>{d.ordersToday}</b><span>Orders today</span></div>
        <a className="a-stat" href="/admin/orders?status=PLACED"><b>{d.toShip}</b><span>To pack or ship</span></a>
        <a className="a-stat" href="/admin/orders?status=PENDING_PAYMENT"><b>{d.pendingPayment}</b><span>Awaiting payment</span></a>
        <div className="a-stat"><b>{rupees(d.revenue30d)}</b><span>Order value, last 30 days</span></div>
      </div>
      <div className="a-two">
        <div className="a-card">
          <h2>Latest orders</h2>
          <div className="a-wrap"><table className="a-table"><tbody>
            {d.recent.map((o) => (
              <tr key={o.orderNo}>
                <td><a href={`/admin/orders/${o.orderNo}`}><b>{o.orderNo}</b></a><br /><span className="muted small">{when(o.createdAt)}</span></td>
                <td>{o.contactName}</td><td><span className={`pill ${o.status}`}>{STATUS_LABEL[o.status]}</span></td><td className="num">{rupees(o.total)}</td>
              </tr>
            ))}
            {d.recent.length === 0 && <tr><td className="muted">No orders yet.</td></tr>}
          </tbody></table></div>
        </div>
        <div className="a-card">
          <h2>Low stock (5 or fewer)</h2>
          {d.lowStock.length === 0 ? <p className="muted">Nothing is running low.</p> : (
            <table className="a-table"><tbody>{d.lowStock.map((l) => <tr key={l.sku}><td>{l.title}<br /><span className="muted small">{l.sku}</span></td><td className="num"><b>{l.stock}</b></td></tr>)}</tbody></table>
          )}
        </div>
      </div>
    </>
  );
}
