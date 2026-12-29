'use client';
import { useEffect, useState } from 'react';
import { useWishlist } from '../../lib/wishlist';
import { rupees } from '../../lib/format';
import WishButton from '../../components/WishButton';
import QuickAdd from '../../components/QuickAdd';

export default function Wishlist() {
  const { list } = useWishlist();
  const [items, setItems] = useState(null);
  useEffect(() => {
    Promise.all(list.map((h) => fetch(`/api/products/${encodeURIComponent(h)}`).then((r) => (r.ok ? r.json() : null)).catch(() => null)))
      .then((all) => setItems(all.filter(Boolean)));
  }, [list]);

  return (
    <div>
      <h1>My wishlist</h1>
      <p className="muted">Saved on this device. Sign-in is not needed.</p>
      {items && items.length === 0 && <p>Nothing saved yet. Tap the heart on any product. <a href="/"><u>Keep shopping</u></a></p>}
      <div className="grid">
        {items?.map((p) => {
          const v = p.variants.find((x) => x.inStock) || p.variants[0];
          return (
            <article className="pcard" key={p.handle}>
              <WishButton handle={p.handle} />
              <a href={`/products/${p.handle}`} className="pic">{p.images[0] ? <img src={p.images[0]} alt="" /> : <b>{p.title[0]}</b>}</a>
              <a href={`/products/${p.handle}`} className="meta">{p.brand && <span className="brand">{p.brand}</span>}<span className="name">{p.title}</span>
                <span className="prices"><strong>{rupees(v.price)}</strong>{Number(v.mrp) > Number(v.price) && <s>{rupees(v.mrp)}</s>}</span></a>
              <div className="addslot"><QuickAdd variantId={v.id} inStock={v.inStock} variantCount={p.variants.length} handle={p.handle} /></div>
            </article>
          );
        })}
      </div>
    </div>
  );
}
