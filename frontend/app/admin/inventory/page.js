'use client';
import { useEffect, useState } from 'react';
import { adm, when } from '../../../lib/admin';

export default function Inventory() {
  const [rows, setRows] = useState(null);
  const [edit, setEdit] = useState({});
  const [q, setQ] = useState('');
  const [low, setLow] = useState(false);
  const [error, setError] = useState('');
  const [msg, setMsg] = useState('');
  const [hist, setHist] = useState(null);

  const load = () => adm('GET', `/api/admin/inventory?q=${encodeURIComponent(q)}&low=${low}`).then((r) => { setRows(r); setEdit({}); }).catch((e) => setError(e.message));
  useEffect(() => { const t = setTimeout(load, 250); return () => clearTimeout(t); }, [q, low]);
  const changes = Object.entries(edit).filter(([id, v]) => v !== '' && Number(v) !== rows.find((r) => r.variantId === Number(id))?.stock);

  async function save() {
    setError(''); setMsg('');
    try {
      await adm('PUT', '/api/admin/inventory', changes.map(([id, v]) => ({ variantId: Number(id), stock: Number(v) })));
      setMsg(`Saved ${changes.length} change${changes.length === 1 ? '' : 's'}.`);
      load();
    } catch (e) { setError(e.message); }
  }
  async function showHistory(r) {
    try { setHist({ r, moves: await adm('GET', `/api/admin/inventory/${r.variantId}/history`) }); } catch (e) { setError(e.message); }
  }

  return (
    <>
      <div className="a-head"><h1>Inventory</h1>{changes.length > 0 && <button className="a-btn" onClick={save}>Save {changes.length} change{changes.length === 1 ? '' : 's'}</button>}</div>
      <p style={{ display: 'flex', gap: 12, flexWrap: 'wrap', alignItems: 'center' }}>
        <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Search product or SKU" aria-label="Search" style={{ maxWidth: 320 }} />
        <label><input type="checkbox" checked={low} onChange={(e) => setLow(e.target.checked)} /> Low stock only (5 or fewer)</label>
      </p>
      {error && <p className="a-error" role="alert">{error}</p>}
      {msg && <p role="status">{msg}</p>}
      <div className="a-card a-wrap">
        <table className="a-table">
          <thead><tr><th>Product</th><th>SKU</th><th className="num">In stock</th><th>New count</th><th></th></tr></thead>
          <tbody>
            {rows?.map((r) => {
              const opts = Object.values(JSON.parse(r.options || '{}')).join(' / ');
              return (
                <tr key={r.variantId} style={r.active ? undefined : { opacity: 0.5 }}>
                  <td>{r.title}{opts && <span className="muted small"> · {opts}</span>}</td><td>{r.sku}</td>
                  <td className="num" style={r.stock <= 5 ? { color: '#b3261e', fontWeight: 700 } : undefined}>{r.stock}</td>
                  <td><input type="number" min="0" style={{ width: 90 }} value={edit[r.variantId] ?? ''} aria-label={`New stock for ${r.sku}`}
                    onChange={(e) => setEdit((s) => ({ ...s, [r.variantId]: e.target.value }))} /></td>
                  <td><button className="a-btn light small" onClick={() => showHistory(r)}>History</button></td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
      {hist && (
        <div className="a-card">
          <h2>{hist.r.title} ({hist.r.sku}) <button className="a-btn light small" onClick={() => setHist(null)}>Close</button></h2>
          {hist.moves.length === 0 ? <p className="muted">No changes recorded.</p> : hist.moves.map((m, i) => (
            <p key={i} className="small">{when(m.at)} · {m.reason.toLowerCase()} · <b>{m.quantity > 0 ? '+' : ''}{m.quantity}</b></p>
          ))}
        </div>
      )}
    </>
  );
}
