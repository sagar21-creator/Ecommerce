'use client';

export default function Error({ reset }) {
  return (
    <div className="policypage" style={{ textAlign: 'center', padding: '48px 16px' }}>
      <h1>We could not load this page</h1>
      <p className="muted">This is usually a short problem. Your cart and orders are safe. Please try again.</p>
      <p><button onClick={reset}>Try again</button> <a className="btn inline ghost" href="/">Go to the home page</a></p>
    </div>
  );
}
