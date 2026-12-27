'use client';
import { useEffect, useState } from 'react';
import { adm } from '../../../lib/admin';

export default function Staff() {
  const [rows, setRows] = useState(null);
  const [email, setEmail] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  useEffect(() => { adm('GET', '/api/admin/staff').then(setRows).catch((e) => setError(e.message)); }, []);

  async function add(e) {
    e.preventDefault(); setBusy(true); setError('');
    try { setRows(await adm('POST', '/api/admin/staff', { email })); setEmail(''); }
    catch (err) { setError(err.message); } finally { setBusy(false); }
  }
  async function remove(id) {
    setError('');
    try { setRows(await adm('DELETE', `/api/admin/staff/${id}`)); } catch (err) { setError(err.message); }
  }

  return (
    <>
      <h1>Staff</h1>
      <p className="muted">Staff can see and update orders and returns. They cannot see products, prices, coupons, revenue or other staff.</p>
      {error && <p className="a-error" role="alert">{error}</p>}
      <form className="a-card a-form" onSubmit={add}>
        <h2>Add a staff member</h2>
        <p className="muted small">They must first create an account on the shop and confirm their email, or sign in with Google.</p>
        <div className="a-row">
          <label>Their email<input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required /></label>
        </div>
        <div><button className="a-btn" disabled={busy}>Make staff</button></div>
      </form>
      <div className="a-card a-wrap">
        <table className="a-table">
          <thead><tr><th>Name</th><th>Email</th><th>Role</th><th></th></tr></thead>
          <tbody>
            {rows?.map((p) => (
              <tr key={p.id}><td>{p.name}</td><td>{p.email}</td><td>{p.role === 'OWNER' ? 'Owner' : 'Staff'}</td>
                <td>{p.role === 'STAFF' && <button className="a-btn light small" onClick={() => remove(p.id)}>Remove</button>}</td></tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}
