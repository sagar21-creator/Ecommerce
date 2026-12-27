'use client';
import { useEffect, useState } from 'react';
import { adm } from '../../../lib/admin';

export default function Collections() {
  const [rows, setRows] = useState(null);
  const [name, setName] = useState('');
  const [open, setOpen] = useState(null);     // collection being edited
  const [items, setItems] = useState([]);     // its products, in order
  const [q, setQ] = useState('');
  const [found, setFound] = useState([]);
  const [error, setError] = useState('');
  const [msg, setMsg] = useState('');

  const load = () => adm('GET', '/api/admin/collections').then(setRows).catch((e) => setError(e.message));
  useEffect(() => { load(); }, []);
  useEffect(() => {
    if (!open || !q.trim()) { setFound([]); return; }
    const t = setTimeout(() => adm('GET', `/api/admin/products?${new URLSearchParams({ q, status: 'ACTIVE' })}`).then((d) => setFound(d.items)).catch(() => {}), 250);
    return () => clearTimeout(t);
  }, [q, open]);

  async function create(e) {
    e.preventDefault(); setError('');
    try { await adm('POST', '/api/admin/collections', { name }); setName(''); load(); } catch (err) { setError(err.message); }
  }
  async function edit(c) {
    setError(''); setMsg(''); setQ('');
    try { const d = await adm('GET', `/api/admin/collections/${c.id}`); setOpen(d); setItems(d.products); } catch (err) { setError(err.message); }
  }
  async function saveProducts() {
    setError(''); setMsg('');
    try { await adm('PUT', `/api/admin/collections/${open.id}/products`, { productIds: items.map((p) => p.id) }); setMsg('Saved.'); load(); } catch (err) { setError(err.message); }
  }
  async function toggle(c) {
    try { await adm('PUT', `/api/admin/collections/${c.id}/active`, { active: !c.active }); load(); } catch (err) { setError(err.message); }
  }
  const move = (i, d) => setItems((s) => { const a = [...s]; const j = i + d; if (j < 0 || j >= a.length) return a; [a[i], a[j]] = [a[j], a[i]]; return a; });

  return (
    <>
      <h1>Collections</h1>
      <p className="muted">Collections are hand-picked groups such as “Winter care pack”. They appear on the home page and in the menu.</p>
      {error && <p className="a-error" role="alert">{error}</p>}
      <form className="a-card a-form" onSubmit={create}>
        <h2>New collection</h2>
        <div className="a-actions"><input value={name} onChange={(e) => setName(e.target.value)} placeholder="e.g. Monsoon essentials" required maxLength={80} aria-label="Collection name" /><button className="a-btn">Create</button></div>
      </form>
      <div className="a-card a-wrap">
        <table className="a-table">
          <thead><tr><th>Name</th><th className="num">Products</th><th>Shown on shop</th><th></th></tr></thead>
          <tbody>{rows?.map((c) => (
            <tr key={c.id}><td><b>{c.name}</b><br /><span className="muted small">/{c.handle}</span></td><td className="num">{c.products}</td>
              <td><button className="a-btn light small" onClick={() => toggle(c)}>{c.active ? 'Shown. Hide it' : 'Hidden. Show it'}</button></td>
              <td><button className="a-btn small" onClick={() => edit(c)}>Edit products</button></td></tr>
          ))}</tbody>
        </table>
      </div>
      {open && (
        <div className="a-card a-form">
          <h2>{open.name}</h2>
          {msg && <p className="a-ok" role="status">{msg}</p>}
          {items.map((p, i) => (
            <div key={p.id} className="a-img">
              {p.image && <img src={p.image} alt="" />}<span style={{ flex: 1 }}>{p.title}</span>
              <button type="button" className="a-btn light small" onClick={() => move(i, -1)} aria-label="Move up">↑</button>
              <button type="button" className="a-btn light small" onClick={() => move(i, 1)} aria-label="Move down">↓</button>
              <button type="button" className="a-btn light small" onClick={() => setItems((s) => s.filter((x) => x.id !== p.id))}>Remove</button>
            </div>
          ))}
          {items.length === 0 && <p className="muted">No products yet.</p>}
          <label>Add a product<input type="search" value={q} onChange={(e) => setQ(e.target.value)} placeholder="Search active products" /></label>
          {found.filter((p) => !items.some((x) => x.id === p.id)).map((p) => (
            <div key={p.id} className="a-img">{p.image && <img src={p.image} alt="" />}<span style={{ flex: 1 }}>{p.title}</span>
              <button type="button" className="a-btn small" onClick={() => setItems((s) => [...s, p])}>Add</button></div>
          ))}
          <div className="a-actions"><button type="button" className="a-btn" onClick={saveProducts}>Save collection</button><button type="button" className="a-btn light" onClick={() => setOpen(null)}>Close</button></div>
        </div>
      )}
    </>
  );
}
