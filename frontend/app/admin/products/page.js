'use client';
import { useEffect, useState } from 'react';
import { adm } from '../../../lib/admin';
import { rupees } from '../../../lib/format';

export default function Products() {
  const [q, setQ] = useState('');
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    const t = setTimeout(() => {
      adm('GET', `/api/admin/products?${new URLSearchParams({ q, status, page })}`).then((d) => { setData(d); setError(''); }).catch((e) => setError(e.message));
    }, 250);
    return () => clearTimeout(t);
  }, [q, status, page]);

  return (
    <>
      <div className="a-head"><h1>Products</h1><a className="a-btn" href="/admin/products/new">Add product</a></div>
      <div className="a-filters">
        <input type="search" placeholder="Search title or brand" value={q} onChange={(e) => { setQ(e.target.value); setPage(0); }} aria-label="Search products" />
        <select value={status} onChange={(e) => { setStatus(e.target.value); setPage(0); }} aria-label="Filter by status">
          <option value="">All</option><option value="ACTIVE">Active</option><option value="DRAFT">Draft</option><option value="ARCHIVED">Archived</option>
        </select>
      </div>
      {error && <p className="a-error">{error}</p>}
      <div className="a-card a-wrap">
        <table className="a-table">
          <thead><tr><th></th><th>Product</th><th>Category</th><th>Status</th><th className="num">Variants</th><th className="num">Stock</th><th className="num">From</th></tr></thead>
          <tbody>
            {data?.items.map((p) => (
              <tr key={p.id}>
                <td>{p.image ? <img className="a-thumb" src={p.image} alt="" /> : <span className="a-thumb" style={{ display: 'block' }} />}</td>
                <td><a href={`/admin/products/${p.id}`}><b>{p.title}</b></a><br /><span className="muted small">{p.brand}</span></td>
                <td>{p.category}</td><td><span className={`pill ${p.status}`}>{p.status.toLowerCase()}</span></td>
                <td className="num">{p.variants}</td><td className="num" style={p.stock <= 5 ? { color: '#b3261e', fontWeight: 700 } : undefined}>{p.stock}</td>
                <td className="num">{p.priceFrom ? rupees(p.priceFrom) : '–'}</td>
              </tr>
            ))}
            {data && data.items.length === 0 && <tr><td colSpan="7" className="muted">No products found.</td></tr>}
          </tbody>
        </table>
      </div>
      <div className="a-actions">
        <button className="a-btn light small" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
        <button className="a-btn light small" disabled={!data?.hasNext} onClick={() => setPage(page + 1)}>Next</button>
      </div>
    </>
  );
}
