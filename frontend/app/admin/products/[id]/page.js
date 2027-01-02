'use client';
import { use, useEffect, useState } from 'react';
import { adm, upload } from '../../../../lib/admin';

const EMPTY_VARIANT = { id: null, sku: '', gtin: '', options: '', mrp: '', price: '', costPrice: '', stock: 0, weightGrams: 100, hsnCode: '' };
const EMPTY = { title: '', handle: '', description: '', brand: '', categoryId: '', countryOfOrigin: 'India', features: '', specifications: '', status: 'DRAFT', metaTitle: '', metaDescription: '', images: [], variants: [{ ...EMPTY_VARIANT }] };

const optionsToText = (o) => Object.entries(o || {}).map(([k, v]) => `${k}: ${v}`).join(', ');
const textToOptions = (t) => Object.fromEntries(t.split(',').map((p) => p.split(':').map((x) => x.trim())).filter(([k, v]) => k && v));
const specsToText = (o) => Object.entries(o || {}).map(([k, v]) => `${k}: ${v}`).join('\n');
const textToSpecs = (t) => Object.fromEntries(t.split('\n').map((l) => { const i = l.indexOf(':'); return i > 0 ? [l.slice(0, i).trim(), l.slice(i + 1).trim()] : null; }).filter(Boolean));
const num = (v) => (v === '' || v === null ? null : Number(v));

export default function ProductForm({ params }) {
  const { id } = use(params);
  const isNew = id === 'new';
  const [f, setF] = useState(isNew ? EMPTY : null);
  const [cats, setCats] = useState([]);
  const [error, setError] = useState('');
  const [saved, setSaved] = useState('');
  const [busy, setBusy] = useState(false);
  const [newCat, setNewCat] = useState('');

  useEffect(() => {
    adm('GET', '/api/admin/categories').then(setCats).catch((e) => setError(e.message));
    if (!isNew) {
      adm('GET', `/api/admin/products/${id}`).then((p) => setF({
        ...p, brand: p.brand || '', metaTitle: p.metaTitle || '', metaDescription: p.metaDescription || '',
        features: (p.features || []).join('\n'), specifications: specsToText(p.specifications),
        images: p.images, variants: p.variants.map((v) => ({ ...v, stockBefore: v.stock, gtin: v.gtin || '', options: optionsToText(v.options), costPrice: v.costPrice ?? '', hsnCode: v.hsnCode || '' })),
      })).catch((e) => setError(e.message));
    }
  }, [id, isNew]);

  if (!f) return error ? <p className="a-error">{error}</p> : <p className="muted">Loading…</p>;
  const set = (k, v) => setF((s) => ({ ...s, [k]: v }));
  const setVariant = (i, k, v) => setF((s) => ({ ...s, variants: s.variants.map((x, j) => (j === i ? { ...x, [k]: v } : x)) }));
  const setImage = (i, k, v) => setF((s) => ({ ...s, images: s.images.map((x, j) => (j === i ? { ...x, [k]: v } : x)) }));

  async function pick(e) {
    const files = [...e.target.files];
    e.target.value = '';
    setError('');
    try {
      for (const file of files) {
        const url = await upload(file);
        setF((s) => ({ ...s, images: [...s.images, { url, alt: '' }] }));
      }
    } catch (err) { setError(err.message); }
  }

  async function addCategory() {
    if (!newCat.trim()) return;
    try {
      const c = await adm('POST', '/api/admin/categories', { name: newCat });
      setCats((x) => [...x, c]); set('categoryId', c.id); setNewCat('');
    } catch (err) { setError(err.message); }
  }

  async function save(e) {
    e.preventDefault();
    setBusy(true); setError(''); setSaved('');
    const body = {
      ...f, categoryId: Number(f.categoryId), handle: f.handle || null,
      features: f.features.split('\n').map((x) => x.trim()).filter(Boolean), specifications: textToSpecs(f.specifications),
      images: f.images.filter((i) => i.url.trim()),
      variants: f.variants.map((v) => ({ ...v, options: textToOptions(v.options), mrp: num(v.mrp), price: num(v.price), costPrice: num(v.costPrice), stock: Number(v.stock), weightGrams: Number(v.weightGrams), gtin: v.gtin || null })),
    };
    try {
      const res = await adm(isNew ? 'POST' : 'PUT', isNew ? '/api/admin/products' : `/api/admin/products/${id}`, body);
      if (isNew) location.href = `/admin/products/${res.id}`;
      else { setSaved('Saved.'); window.scrollTo({ top: 0, behavior: 'smooth' }); }
    } catch (err) { setError(err.message); window.scrollTo({ top: 0, behavior: 'smooth' }); }
    finally { setBusy(false); }
  }

  return (
    <form className="a-form" onSubmit={save}>
      <div className="a-head"><h1>{isNew ? 'New product' : f.title}</h1>
        <div className="a-actions">
          <a className="a-btn light" href="/admin/products">Back</a>
          <button className="a-btn" disabled={busy}>{busy ? 'Saving…' : 'Save product'}</button>
        </div>
      </div>
      {error && <p className="a-error" role="alert">{error}</p>}
      {saved && <p className="a-ok" role="status">{saved}</p>}

      <div className="a-card">
        <h2>Details</h2>
        <label>Title<input value={f.title} onChange={(e) => set('title', e.target.value)} required maxLength={150} /></label>
        <label>Description<textarea rows={5} value={f.description} onChange={(e) => set('description', e.target.value)} required /></label>
        <div className="a-row">
          <label>Brand<input value={f.brand} onChange={(e) => set('brand', e.target.value)} /></label>
          <label>Category
            <select value={f.categoryId} onChange={(e) => set('categoryId', e.target.value)} required>
              <option value="">Choose…</option>{cats.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
            </select>
          </label>
          <label>Status
            <select value={f.status} onChange={(e) => set('status', e.target.value)}>
              <option value="DRAFT">Draft (hidden)</option><option value="ACTIVE">Active (visible)</option><option value="ARCHIVED">Archived (hidden)</option>
            </select>
          </label>
        </div>
        <div className="a-actions"><input placeholder="New category name" value={newCat} onChange={(e) => setNewCat(e.target.value)} aria-label="New category name" />
          <button type="button" className="a-btn light small" onClick={addCategory}>Add category</button></div>
      </div>

      <div className="a-card">
        <h2>Pictures</h2>
        {f.images.map((img, i) => (
          <div key={i} className="a-img">
            <img src={img.url} alt="" />
            <input value={img.alt} onChange={(e) => setImage(i, 'alt', e.target.value)} placeholder="Short description of the picture" aria-label="Picture description" />
            <button type="button" className="a-btn light small" disabled={i === 0} onClick={() => setF((s) => { const a = [...s.images]; [a[i - 1], a[i]] = [a[i], a[i - 1]]; return { ...s, images: a }; })} aria-label="Move up">↑</button>
            <button type="button" className="a-btn light small" onClick={() => setF((s) => ({ ...s, images: s.images.filter((_, j) => j !== i) }))}>Remove</button>
          </div>
        ))}
        <label>Add pictures (JPG, PNG or WebP, up to 3 MB each). The first one is the main picture.<input type="file" accept="image/jpeg,image/png,image/webp" multiple onChange={pick} /></label>
      </div>

      <div className="a-card">
        <h2>Variants, prices and stock</h2>
        <p className="muted small">Add one row per size, colour or pack. Options look like “Size: 250 ml, Colour: Red”. Leave the barcode empty if you do not have a real one.</p>
        {f.variants.map((v, i) => (
          <div key={i} className="a-card" style={{ background: '#faf8f5' }}>
            <div className="a-row">
              <label>SKU<input value={v.sku} onChange={(e) => setVariant(i, 'sku', e.target.value)} required maxLength={40} /></label>
              <label>Options<input value={v.options} onChange={(e) => setVariant(i, 'options', e.target.value)} placeholder="Size: 250 ml" /></label>
              <label>Barcode (GTIN)<input value={v.gtin} onChange={(e) => setVariant(i, 'gtin', e.target.value.trim())} inputMode="numeric" maxLength={14} /></label>
            </div>
            <div className="a-row">
              <label>MRP (₹)<input type="number" step="0.01" min="0.01" value={v.mrp} onChange={(e) => setVariant(i, 'mrp', e.target.value)} required /></label>
              <label>Selling price (₹)<input type="number" step="0.01" min="0.01" value={v.price} onChange={(e) => setVariant(i, 'price', e.target.value)} required /></label>
              <label>Your cost (₹, private)<input type="number" step="0.01" min="0" value={v.costPrice} onChange={(e) => setVariant(i, 'costPrice', e.target.value)} /></label>
            </div>
            <div className="a-row">
              <label>Stock<input type="number" min="0" value={v.stock} onChange={(e) => setVariant(i, 'stock', e.target.value)} required /></label>
              <label>Weight (grams, with packing)<input type="number" min="1" value={v.weightGrams} onChange={(e) => setVariant(i, 'weightGrams', e.target.value)} required /></label>
              <label>HSN code<input value={v.hsnCode} onChange={(e) => setVariant(i, 'hsnCode', e.target.value)} maxLength={8} /></label>
            </div>
            {f.variants.length > 1 && <div><button type="button" className="a-btn light small" onClick={() => setF((s) => ({ ...s, variants: s.variants.filter((_, j) => j !== i) }))}>Remove this variant</button></div>}
          </div>
        ))}
        <div><button type="button" className="a-btn light" onClick={() => setF((s) => ({ ...s, variants: [...s.variants, { ...EMPTY_VARIANT }] }))}>Add variant</button></div>
      </div>

      <div className="a-card">
        <h2>Highlights and details</h2>
        <label>Key features (one per line)<textarea rows={4} value={f.features} onChange={(e) => set('features', e.target.value)} /></label>
        <label>Specifications (one per line, like “Material: Steel”)<textarea rows={4} value={f.specifications} onChange={(e) => set('specifications', e.target.value)} /></label>
        <label>Country of origin<input value={f.countryOfOrigin} onChange={(e) => set('countryOfOrigin', e.target.value)} /></label>
      </div>

      <div className="a-card">
        <h2>Search engines</h2>
        <label>Page title (optional)<input value={f.metaTitle} onChange={(e) => set('metaTitle', e.target.value)} maxLength={150} /></label>
        <label>Search description (optional)<textarea rows={2} value={f.metaDescription} onChange={(e) => set('metaDescription', e.target.value)} maxLength={300} /></label>
        <label>Web address ending (leave empty to make it from the title)<input value={f.handle || ''} onChange={(e) => set('handle', e.target.value)} placeholder="e.g. cetaphil-gentle-cleanser-250ml" /></label>
      </div>
      <div><button className="a-btn" disabled={busy}>{busy ? 'Saving…' : 'Save product'}</button></div>
    </form>
  );
}
