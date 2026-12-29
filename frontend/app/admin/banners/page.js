'use client';
import { useEffect, useState } from 'react';
import { adm, upload } from '../../../lib/admin';

const blank = () => ({ id: null, eyebrow: '', title: '', note: '', cta: 'Shop now', href: '/', image: '', sortOrder: 0, active: true });

export default function Banners() {
  const [rows, setRows] = useState(null);
  const [f, setF] = useState(blank());
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  useEffect(() => { adm('GET', '/api/admin/banners').then(setRows).catch((e) => setError(e.message)); }, []);
  const set = (k, v) => setF((s) => ({ ...s, [k]: v }));

  async function pick(e) {
    const file = e.target.files[0]; e.target.value = '';
    if (!file) return;
    setBusy(true); setError('');
    try { set('image', await upload(file)); } catch (err) { setError(err.message); } finally { setBusy(false); }
  }
  async function save(e) {
    e.preventDefault(); setBusy(true); setError('');
    try {
      const body = { ...f, sortOrder: Number(f.sortOrder) };
      setRows(f.id ? await adm('PUT', `/api/admin/banners/${f.id}`, body) : await adm('POST', '/api/admin/banners', body));
      setF(blank());
    } catch (err) { setError(err.message); } finally { setBusy(false); }
  }
  async function remove(id) {
    if (!window.confirm('Delete this banner?')) return;
    try { setRows(await adm('DELETE', `/api/admin/banners/${id}`)); } catch (err) { setError(err.message); }
  }

  return (
    <>
      <h1>Home page banners</h1>
      <p className="muted">These slide at the top of your home page. With none here, the home page shows your season packs. A good banner picture is wide, about 1600 × 600 pixels, with the main part on the right because the text sits on the left. JPG, PNG or WebP under 3 MB.</p>
      {error && <p className="a-error" role="alert">{error}</p>}
      <form className="a-card a-form" onSubmit={save}>
        <h2>{f.id ? 'Edit banner' : 'New banner'}</h2>
        <div className="a-row">
          <label>Small heading (optional)<input value={f.eyebrow} maxLength={60} onChange={(e) => set('eyebrow', e.target.value)} /></label>
          <label>Big heading<input value={f.title} maxLength={80} required onChange={(e) => set('title', e.target.value)} /></label>
        </div>
        <div className="a-row">
          <label>Line below (optional)<input value={f.note} maxLength={140} onChange={(e) => set('note', e.target.value)} /></label>
          <label>Button text<input value={f.cta} maxLength={30} required onChange={(e) => set('cta', e.target.value)} /></label>
          <label>Button goes to<input value={f.href} maxLength={200} required onChange={(e) => set('href', e.target.value)} placeholder="/?collection=winter-care-pack" /></label>
        </div>
        <div className="a-row">
          <label>Picture<input type="file" accept="image/jpeg,image/png,image/webp" onChange={pick} disabled={busy} /></label>
          <label>Or picture address (https://)<input value={f.image} maxLength={300} onChange={(e) => set('image', e.target.value)} /></label>
          <label>Order (smaller first)<input type="number" value={f.sortOrder} onChange={(e) => set('sortOrder', e.target.value)} /></label>
          <label><input type="checkbox" checked={f.active} onChange={(e) => set('active', e.target.checked)} /> Show on the site</label>
        </div>
        {f.image && <img src={f.image} alt="" style={{ maxWidth: 360, borderRadius: 10 }} />}
        <div style={{ display: 'flex', gap: 8 }}>
          <button className="a-btn" disabled={busy}>{f.id ? 'Save changes' : 'Add banner'}</button>
          {f.id && <button type="button" className="a-btn light" onClick={() => setF(blank())}>Cancel</button>}
        </div>
      </form>
      <div className="a-card a-wrap">
        <table className="a-table">
          <thead><tr><th>Picture</th><th>Heading</th><th>Goes to</th><th>Order</th><th>Shown</th><th></th></tr></thead>
          <tbody>
            {rows?.map((b) => (
              <tr key={b.id}>
                <td>{b.image ? <img src={b.image} alt="" style={{ width: 90, borderRadius: 6 }} /> : <span className="muted">none</span>}</td>
                <td><b>{b.title}</b><br /><span className="muted small">{b.eyebrow}</span></td><td>{b.href}</td><td>{b.sortOrder}</td><td>{b.active ? 'Yes' : 'No'}</td>
                <td><button className="a-btn light small" onClick={() => { setF({ ...b, eyebrow: b.eyebrow || '', note: b.note || '', image: b.image || '' }); window.scrollTo({ top: 0 }); }}>Edit</button>{' '}
                  <button className="a-btn light small" onClick={() => remove(b.id)}>Delete</button></td>
              </tr>
            ))}
            {rows && rows.length === 0 && <tr><td colSpan={6} className="muted">No banners yet.</td></tr>}
          </tbody>
        </table>
      </div>
    </>
  );
}
