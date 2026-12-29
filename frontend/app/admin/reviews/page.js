'use client';
import { useEffect, useState } from 'react';
import { adm, when } from '../../../lib/admin';

const TABS = [['PENDING', 'To approve'], ['APPROVED', 'Showing'], ['REJECTED', 'Hidden']];

export default function Reviews() {
  const [tab, setTab] = useState('PENDING');
  const [rows, setRows] = useState(null);
  const [error, setError] = useState('');
  const load = (t = tab) => adm('GET', `/api/admin/reviews?status=${t}`).then(setRows).catch((e) => setError(e.message));
  useEffect(() => { setRows(null); load(tab); }, [tab]);

  async function decide(id, status) {
    setError('');
    try { await adm('POST', `/api/admin/reviews/${id}/decide`, { status }); load(); } catch (e) { setError(e.message); }
  }
  return (
    <>
      <h1>Reviews</h1>
      <p className="muted">Only customers who received the product can write a review. Approve genuine ones. Hide anything abusive, off topic or with personal details.</p>
      <div className="a-tabs">{TABS.map(([k, l]) => <button key={k} className={k === tab ? 'on' : ''} onClick={() => setTab(k)}>{l}</button>)}</div>
      {error && <p className="a-error" role="alert">{error}</p>}
      {!rows ? <p>Loading…</p> : rows.length === 0 ? <p className="muted">Nothing here.</p> : rows.map((r) => (
        <div className="a-card" key={r.id}>
          <p><b>{'★'.repeat(r.rating)}{'☆'.repeat(5 - r.rating)}</b> {r.title && <b>{r.title}</b>}</p>
          <p>{r.body}</p>
          <p className="muted small">{r.author} on <a href={`/products/${r.handle}`} target="_blank" rel="noreferrer">{r.product}</a> · {when(r.createdAt)}</p>
          <p>
            {r.status !== 'APPROVED' && <button onClick={() => decide(r.id, 'APPROVED')}>Approve</button>} {' '}
            {r.status !== 'REJECTED' && <button className="ghost" onClick={() => decide(r.id, 'REJECTED')}>Hide</button>}
          </p>
        </div>
      ))}
    </>
  );
}
