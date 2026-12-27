'use client';
import { useEffect, useState } from 'react';
import { send } from '../../../lib/csrf';

const BLANK = { recipient: '', phone: '', line1: '', line2: '', city: '', state: '', pinCode: '', isDefault: false };

export default function Addresses() {
  const [rows, setRows] = useState(null);
  const [f, setF] = useState(BLANK);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const call = async (url, method, body) => {
    const res = await send(url, method, body);
    if (res.status === 401) { window.location.replace('/account'); return null; }
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.errors ? 'Please check your details. Phone is 10 digits and PIN is 6 digits.' : data.detail || 'Something went wrong.');
    return data;
  };
  useEffect(() => { fetch('/api/account/addresses').then((r) => (r.status === 401 ? window.location.replace('/account') : r.json().then(setRows))).catch(() => setError('Could not load.')); }, []);
  const set = (k) => (e) => setF((x) => ({ ...x, [k]: e.target.type === 'checkbox' ? e.target.checked : e.target.value }));
  const run = async (fn) => { setError(''); try { const r = await fn(); if (r) setRows(r); return r; } catch (e) { setError(e.message); } };

  async function add(e) {
    e.preventDefault(); setBusy(true);
    const r = await run(() => call('/api/account/addresses', 'POST', { ...f, phone: f.phone.replace(/\D/g, '').slice(-10) }));
    if (r) setF(BLANK);
    setBusy(false);
  }

  return (
    <div className="auth" style={{ maxWidth: 520 }}>
      <h1>Saved addresses</h1>
      {error && <p role="alert" className="err">{error}</p>}
      <div style={{ display: 'grid', gap: 10 }}>
        {rows?.map((a) => (
          <div key={a.id} className="summary">
            <p><strong>{a.recipient}</strong> · {a.phone} {a.isDefault && <em className="muted">(default)</em>}<br />
              {a.line1}{a.line2 ? ', ' + a.line2 : ''}<br />{a.city}, {a.state} {a.pinCode}</p>
            <p>
              {!a.isDefault && <button className="link" onClick={() => run(() => call(`/api/account/addresses/${a.id}/default`, 'PUT'))}>Make default</button>}{' '}
              <button className="link" onClick={() => run(() => call(`/api/account/addresses/${a.id}`, 'DELETE'))}>Remove</button>
            </p>
          </div>
        ))}
      </div>
      <form onSubmit={add}>
        <h2>Add an address</h2>
        <input placeholder="Name of the person receiving" aria-label="Recipient" value={f.recipient} onChange={set('recipient')} required maxLength={100} autoComplete="name" />
        <input placeholder="Mobile number" aria-label="Phone" value={f.phone} onChange={set('phone')} required inputMode="tel" autoComplete="tel" />
        <input placeholder="House no, building, street" aria-label="Address line 1" value={f.line1} onChange={set('line1')} required maxLength={200} autoComplete="address-line1" />
        <input placeholder="Area, landmark (optional)" aria-label="Address line 2" value={f.line2} onChange={set('line2')} maxLength={200} autoComplete="address-line2" />
        <input placeholder="PIN code" aria-label="PIN code" value={f.pinCode} onChange={set('pinCode')} required inputMode="numeric" maxLength={6} autoComplete="postal-code" />
        <input placeholder="City" aria-label="City" value={f.city} onChange={set('city')} required maxLength={80} autoComplete="address-level2" />
        <input placeholder="State" aria-label="State" value={f.state} onChange={set('state')} required maxLength={80} autoComplete="address-level1" />
        <label><input type="checkbox" checked={f.isDefault} onChange={set('isDefault')} /> Use as my default address</label>
        <button disabled={busy}>Save address</button>
      </form>
    </div>
  );
}
