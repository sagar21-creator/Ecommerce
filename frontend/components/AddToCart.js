'use client';
import { useState } from 'react';
import { addItem } from '../lib/cart';

export default function AddToCart({ variantId, inStock }) {
  const [busy, setBusy] = useState(false);
  const [added, setAdded] = useState(false);
  const [error, setError] = useState('');

  async function add() {
    setBusy(true);
    setError('');
    try {
      await addItem(variantId);
      setAdded(true);
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="buy">
      {error && <p role="alert" className="err">{error}</p>}
      {added ? (
        <a className="btn" href="/cart">Added. Go to cart</a>
      ) : (
        <button onClick={add} disabled={!inStock || busy}>
          {!inStock ? 'Out of stock' : busy ? 'Adding…' : 'Add to cart'}
        </button>
      )}
    </div>
  );
}
