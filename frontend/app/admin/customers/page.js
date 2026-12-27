'use client';
import { useEffect, useState } from 'react';
import { adm, when } from '../../../lib/admin';
import { rupees } from '../../../lib/format';

export default function Customers() {
  const [rows, setRows] = useState(null);
  const [q, setQ] = useState('');
  const [error, setError] = useState('');
  useEffect(() => {
    const t = setTimeout(() => adm('GET', `/api/admin/customers?q=${encodeURIComponent(q)}`).then(setRows).catch((e) => setError(e.message)), 250);
    return () => clearTimeout(t);
  }, [q]);

  return (
    <>
      <h1>Customers</h1>
      <p className="muted">Everyone who has placed an order, including guests. Spent counts paid orders only.</p>
      <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Search name, email or phone" aria-label="Search customers" style={{ maxWidth: 360 }} />
      {error && <p className="a-error" role="alert">{error}</p>}
      <div className="a-card a-wrap">
        <table className="a-table">
          <thead><tr><th>Customer</th><th>Phone</th><th className="num">Orders</th><th className="num">Spent</th><th>Last order</th><th>Account</th></tr></thead>
          <tbody>
            {rows?.map((c) => (
              <tr key={c.email}><td><b>{c.name}</b><br /><span className="muted small">{c.email}</span></td><td>{c.phone}</td>
                <td className="num">{c.orders}</td><td className="num">{rupees(c.spent)}</td><td>{when(c.lastOrder)}</td><td>{c.hasAccount ? 'Yes' : 'Guest'}</td></tr>
            ))}
            {rows && rows.length === 0 && <tr><td colSpan={6} className="muted">No customers yet.</td></tr>}
          </tbody>
        </table>
      </div>
    </>
  );
}
