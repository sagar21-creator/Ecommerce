import { CUSTOMER_LABEL, CUSTOMER_HELP, steps, stepIndex } from '../lib/status';

export default function OrderProgress({ status, delivery }) {
  const list = steps(delivery);
  const at = stepIndex(status, delivery);
  return (
    <div className="oprog">
      <p className={`notice${status === 'CANCELLED' ? '' : status === 'PENDING_PAYMENT' ? '' : ' ok'}`}><strong>{CUSTOMER_LABEL[status] || status}</strong><br />{CUSTOMER_HELP[status]}</p>
      {at >= 0 && (
        <ol aria-label="Order progress">
          {list.map(([k, label], i) => <li key={k} className={i < at ? 'done' : i === at ? 'now' : ''} aria-current={i === at ? 'step' : undefined}>{label}</li>)}
        </ol>
      )}
    </div>
  );
}
