'use client';
import { useEffect, useState } from 'react';
import { readList } from '../lib/wishlist';
import { rupees } from '../lib/format';

/** Products this visitor opened lately. Stored in this browser only. */
export default function RecentlyViewed({ title = 'Recently viewed', exclude }) {
  const [items, setItems] = useState([]);
  useEffect(() => {
    const handles = readList('recent').filter((h) => h !== exclude).slice(0, 8);
    Promise.all(handles.map((h) => fetch(`/api/products/${encodeURIComponent(h)}`).then((r) => (r.ok ? r.json() : null)).catch(() => null)))
      .then((all) => setItems(all.filter(Boolean)));
  }, [exclude]);
  if (items.length === 0) return null;
  return (
    <section className="sec">
      <h2>{title}</h2>
      <div className="rail">
        {items.map((p) => {
          const v = p.variants.find((x) => x.inStock) || p.variants[0];
          return (
            <a key={p.handle} href={`/products/${p.handle}`} className="pcard">
              <span className="pic">{p.images[0] ? <img src={p.images[0]} alt="" loading="lazy" /> : <b>{p.title[0]}</b>}</span>
              <span className="meta">{p.brand && <span className="brand">{p.brand}</span>}<span className="name">{p.title}</span>
                <span className="prices"><strong>{rupees(v.price)}</strong></span></span>
            </a>
          );
        })}
      </div>
    </section>
  );
}
