'use client';
import { useEffect, useState } from 'react';
import { useParams } from 'next/navigation';
import { adm } from '../../../../../lib/admin';

/** Packing slip: no prices, so it can go inside the parcel. Print it, or save as PDF from the print window. */
export default function Slip() {
  const { orderNo } = useParams();
  const [o, setO] = useState(null);
  const [error, setError] = useState('');
  useEffect(() => { adm('GET', `/api/admin/orders/${orderNo}`).then(setO).catch((e) => setError(e.message)); }, [orderNo]);
  if (error) return <p className="a-error">{error}</p>;
  if (!o) return <p className="muted">Loading…</p>;
  const a = o.address || {};
  const cod = Number(o.row.codAmount) > 0;

  return (
    <div className="slip">
      <p className="noprint"><button className="a-btn" onClick={() => window.print()}>Print</button> <a href={`/admin/orders/${orderNo}`}>Back to order</a></p>
      <h1>Packing slip · {o.row.orderNo}</h1>
      {o.row.deliveryType === 'PICKUP' ? (
        <p><b>Customer pickup</b><br />{o.row.contactName} · {o.phone}<br />Pickup code: <b>{o.pickupCode}</b></p>
      ) : (
        <p><b>Ship to</b><br />{a.recipient || o.row.contactName} · {a.phone || o.phone}<br />{a.line1}{a.line2 ? ', ' + a.line2 : ''}<br />{a.city}, {a.state} {a.pinCode}</p>
      )}
      {cod && <p className="slipcod">CASH ON DELIVERY: collect Rs. {Number(o.row.codAmount).toFixed(2)}</p>}
      <table className="a-table">
        <thead><tr><th>✓</th><th>Item</th><th>SKU</th><th className="num">Qty</th></tr></thead>
        <tbody>{o.lines.map((l) => <tr key={l.sku}><td>☐</td><td>{l.title}</td><td>{l.sku}</td><td className="num"><b>{l.quantity}</b></td></tr>)}</tbody>
      </table>
      <p className="muted small">Record a video while opening this parcel if there is any problem. Returns: damaged, expired or not-as-shown items only.</p>
    </div>
  );
}
