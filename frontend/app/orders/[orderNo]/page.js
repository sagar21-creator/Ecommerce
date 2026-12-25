'use client';
import { useEffect, useState } from 'react';
import { useParams } from 'next/navigation';
import { rupees } from '../../../lib/format';

export default function Order() {
  const { orderNo } = useParams();
  const [o, setO] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    // The link token travels in the address, so there is nothing to keep in browser storage.
    const token = new URLSearchParams(window.location.search).get('t');
    fetch(`/api/orders/${orderNo}`, { headers: token ? { 'X-Order-Token': token } : {} })
      .then(async (r) => (r.ok ? setO(await r.json()) : setError('We could not find this order. Sign in, or use the full link you were given after ordering.')))
      .catch(() => setError('Could not reach the server. Try again.'));
  }, [orderNo]);

  if (error) return <p role="alert" className="err">{error}</p>;
  if (!o) return <p>Loading…</p>;
  const waiting = o.status === 'PENDING_PAYMENT';

  return (
    <div className="order">
      <h1>Order {o.orderNo}</h1>
      <p className={waiting ? 'notice' : 'notice ok'}>
        {waiting ? 'Waiting for payment. Online payment is added in the next step, so this order is not paid yet. Unpaid orders are cancelled after 30 minutes.'
          : o.status === 'CANCELLED' ? 'This order was cancelled.' : `Status: ${o.status.replaceAll('_', ' ').toLowerCase()}`}
      </p>
      <div className="lines">
        {o.items.map((i) => (
          <div className="line plain" key={i.sku}>
            <div><strong>{i.title}</strong><br /><span className="muted">Qty {i.quantity} × {rupees(i.unitPrice)}</span></div>
            <strong>{rupees(i.unitPrice * i.quantity)}</strong>
          </div>
        ))}
      </div>
      <div className="summary">
        <p className="row"><span>Subtotal</span><span>{rupees(o.subtotal)}</span></p>
        {Number(o.discount) > 0 && <p className="row save"><span>Discount</span><span>− {rupees(o.discount)}</span></p>}
        <p className="row"><span>Delivery</span><span>{Number(o.shippingFee) > 0 ? rupees(o.shippingFee) : 'Free'}</span></p>
        <p className="row big"><span>Total</span><span>{rupees(o.total)}</span></p>
        {Number(o.payOnDelivery) > 0 && <p className="row"><span>Pay online</span><span>{rupees(o.payNow)}</span></p>}
        {Number(o.payOnDelivery) > 0 && <p className="row"><span>Cash on delivery</span><span>{rupees(o.payOnDelivery)}</span></p>}
      </div>
      {o.delivery === 'PICKUP' ? (
        <div className="summary"><h2>Pickup</h2><p>{o.pickupAddress}</p>
          {o.pickupCode ? <p>Show this code: <strong className="code">{o.pickupCode}</strong></p> : <p className="muted">Your pickup code appears after payment.</p>}</div>
      ) : (
        <div className="summary"><h2>Delivery address</h2>
          <p>{o.address.recipient}, {o.address.phone}<br />{o.address.line1}{o.address.line2 ? ', ' + o.address.line2 : ''}<br />{o.address.city}, {o.address.state} {o.address.pinCode}</p></div>
      )}
    </div>
  );
}
