'use client';
import { useEffect, useState } from 'react';
import { adm } from '../../../lib/admin';
import { rupees } from '../../../lib/format';

export default function Reports() {
  const [days, setDays] = useState(30);
  const [r, setR] = useState(null);
  const [error, setError] = useState('');
  useEffect(() => { setR(null); adm('GET', `/api/admin/reports?days=${days}`).then(setR).catch((e) => setError(e.message)); }, [days]);
  const max = r ? Math.max(1, ...r.days.map((d) => Number(d.revenue))) : 1;

  return (
    <>
      <div className="a-head">
        <h1>Reports</h1>
        <span>
          <select value={days} onChange={(e) => setDays(Number(e.target.value))} aria-label="Period">
            <option value={7}>Last 7 days</option><option value={30}>Last 30 days</option><option value={90}>Last 90 days</option><option value={365}>Last year</option>
          </select>{' '}
          <a className="a-btn light small" href={`/api/admin/reports/orders.csv?days=${days}`}>Download orders (CSV)</a>
        </span>
      </div>
      {error && <p className="a-error" role="alert">{error}</p>}
      {r && (
        <>
          <div className="a-card"><p>
            <b>{rupees(r.revenue)}</b> from <b>{r.orders}</b> paid orders. Average order <b>{rupees(r.averageOrder)}</b>.
          </p></div>
          <div className="a-card">
            <h2>Sales per day</h2>
            {r.days.length === 0 && <p className="muted">No paid orders in this period.</p>}
            <div style={{ display: 'grid', gap: 4 }}>
              {r.days.map((d) => (
                <div key={d.day} style={{ display: 'grid', gridTemplateColumns: '84px minmax(0,1fr) 90px', gap: 8, alignItems: 'center', fontSize: '.85rem' }}>
                  <span className="muted">{d.day.slice(5)}</span>
                  <span style={{ background: 'var(--ink)', height: 10, borderRadius: 3, width: `${(Number(d.revenue) / max) * 100}%`, minWidth: 2 }} />
                  <span style={{ textAlign: 'right' }}>{rupees(d.revenue)}</span>
                </div>
              ))}
            </div>
          </div>
          <div className="a-card a-wrap">
            <h2>Top products</h2>
            <table className="a-table">
              <thead><tr><th>Product</th><th className="num">Sold</th><th className="num">Sales</th><th className="num">Profit</th></tr></thead>
              <tbody>
                {r.top.map((t) => <tr key={t.title}><td>{t.title}</td><td className="num">{t.units}</td><td className="num">{rupees(t.revenue)}</td>
                  <td className="num">{t.profit == null ? <span className="muted">add cost price</span> : rupees(t.profit)}</td></tr>)}
              </tbody>
            </table>
          </div>
          <div className="a-card a-wrap">
            <h2>Coupons used</h2>
            {r.coupons.length === 0 ? <p className="muted">No coupon orders in this period.</p> : (
              <table className="a-table">
                <thead><tr><th>Code</th><th className="num">Orders</th><th className="num">Discount given</th></tr></thead>
                <tbody>{r.coupons.map((c) => <tr key={c.code}><td>{c.code}</td><td className="num">{c.orders}</td><td className="num">{rupees(c.discount)}</td></tr>)}</tbody>
              </table>
            )}
          </div>
        </>
      )}
    </>
  );
}
