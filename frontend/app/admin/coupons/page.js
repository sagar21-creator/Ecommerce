'use client';
import { useEffect, useState } from 'react';
import { adm, when } from '../../../lib/admin';
import { rupees } from '../../../lib/format';

const local = (d) => new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 16);
const blank = () => ({ code: '', type: 'PERCENT', value: '', minOrder: '', maxDiscount: '', startsAt: local(new Date()), endsAt: local(new Date(Date.now() + 30 * 864e5)), totalLimit: '', perCustomerLimit: 1 });

export default function Coupons() {
  const [rows, setRows] = useState(null);
  const [f, setF] = useState(blank());
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const load = () => adm('GET', '/api/admin/coupons').then(setRows).catch((e) => setError(e.message));
  useEffect(() => { load(); }, []);
  const set = (k, v) => setF((s) => ({ ...s, [k]: v }));
  const n = (v) => (v === '' ? null : Number(v));

  async function add(e) {
    e.preventDefault(); setBusy(true); setError('');
    try {
      await adm('POST', '/api/admin/coupons', {
        ...f, value: Number(f.value), minOrder: n(f.minOrder), maxDiscount: n(f.maxDiscount), totalLimit: n(f.totalLimit),
        perCustomerLimit: Number(f.perCustomerLimit), startsAt: new Date(f.startsAt).toISOString(), endsAt: new Date(f.endsAt).toISOString(),
      });
      setF(blank()); load();
    } catch (err) { setError(err.message); } finally { setBusy(false); }
  }
  async function end(id) { try { await adm('POST', `/api/admin/coupons/${id}/end`); load(); } catch (err) { setError(err.message); } }

  return (
    <>
      <h1>Coupons</h1>
      {error && <p className="a-error" role="alert">{error}</p>}
      <form className="a-card a-form" onSubmit={add}>
        <h2>New coupon</h2>
        <div className="a-row">
          <label>Code (letters and numbers)<input value={f.code} onChange={(e) => set('code', e.target.value.toUpperCase())} required pattern="[A-Za-z0-9]{3,30}" /></label>
          <label>Type<select value={f.type} onChange={(e) => set('type', e.target.value)}><option value="PERCENT">Percent off</option><option value="FLAT">Flat amount off</option></select></label>
          <label>{f.type === 'PERCENT' ? 'Percent' : 'Amount (₹)'}<input type="number" step="0.01" min="0.01" value={f.value} onChange={(e) => set('value', e.target.value)} required /></label>
        </div>
        <div className="a-row">
          <label>Minimum order (₹)<input type="number" min="0" value={f.minOrder} onChange={(e) => set('minOrder', e.target.value)} /></label>
          <label>Maximum discount (₹, optional)<input type="number" min="0.01" step="0.01" value={f.maxDiscount} onChange={(e) => set('maxDiscount', e.target.value)} /></label>
          <label>Times each customer can use it<input type="number" min="1" value={f.perCustomerLimit} onChange={(e) => set('perCustomerLimit', e.target.value)} required /></label>
        </div>
        <div className="a-row">
          <label>Starts<input type="datetime-local" value={f.startsAt} onChange={(e) => set('startsAt', e.target.value)} required /></label>
          <label>Ends<input type="datetime-local" value={f.endsAt} onChange={(e) => set('endsAt', e.target.value)} required /></label>
          <label>Total uses allowed (optional)<input type="number" min="1" value={f.totalLimit} onChange={(e) => set('totalLimit', e.target.value)} /></label>
        </div>
        <div><button className="a-btn" disabled={busy}>Create coupon</button></div>
      </form>
      <div className="a-card a-wrap">
        <table className="a-table">
          <thead><tr><th>Code</th><th>Discount</th><th>Minimum</th><th>Valid</th><th className="num">Used</th><th></th></tr></thead>
          <tbody>
            {rows?.map((c) => {
              const live = new Date(c.endsAt) > new Date() && new Date(c.startsAt) <= new Date();
              return (
                <tr key={c.id}>
                  <td><b>{c.code}</b></td>
                  <td>{c.type === 'PERCENT' ? `${Number(c.value)}%${c.maxDiscount ? ` up to ${rupees(c.maxDiscount)}` : ''}` : rupees(c.value)}</td>
                  <td>{Number(c.minOrder) ? rupees(c.minOrder) : '–'}</td>
                  <td>{when(c.startsAt)} to {when(c.endsAt)} {live ? <span className="pill ACTIVE">live</span> : <span className="pill ARCHIVED">not live</span>}</td>
                  <td className="num">{c.used}{c.totalLimit ? ` / ${c.totalLimit}` : ''}</td>
                  <td>{live && <button className="a-btn light small" onClick={() => end(c.id)}>End now</button>}</td>
                </tr>
              );
            })}
            {rows && rows.length === 0 && <tr><td colSpan="6" className="muted">No coupons yet.</td></tr>}
          </tbody>
        </table>
      </div>
    </>
  );
}
