export const metadata = { title: 'Page not found', robots: { index: false } };

export default function NotFound() {
  return (
    <div className="policypage" style={{ textAlign: 'center', padding: '48px 16px' }}>
      <h1>We could not find that page</h1>
      <p className="muted">The link may be old, or the product may no longer be sold.</p>
      <p><a className="btn inline" href="/">Go to the home page</a> <a className="btn inline ghost" href="/brands">Browse brands</a></p>
    </div>
  );
}
