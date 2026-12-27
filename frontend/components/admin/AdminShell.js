'use client';
import { useEffect, useState } from 'react';
import { usePathname } from 'next/navigation';

const LINKS = [['/admin', 'Dashboard'], ['/admin/orders', 'Orders'],
  ['/admin/returns', 'Returns'], ['/admin/products', 'Products'], ['/admin/collections', 'Collections'], ['/admin/coupons', 'Coupons']];

export default function AdminShell({ children }) {
  const [me, setMe] = useState(undefined);
  const path = usePathname();
  useEffect(() => {
    fetch('/api/auth/me').then((r) => (r.ok ? r.json() : null)).then(setMe).catch(() => setMe(null));
  }, []);

  if (me === undefined) return <div className="admin"><p className="muted">Loading…</p></div>;
  if (!me) return <div className="admin"><div className="a-card"><h1>Admin</h1><p>Please sign in with your owner account.</p><a className="btn inline" href="/account">Sign in</a></div></div>;
  if (!['OWNER', 'STAFF'].includes(me.role)) return <div className="admin"><div className="a-card"><h1>No access</h1><p>This account is not a shop owner or staff account.</p><a className="btn inline" href="/">Back to the shop</a></div></div>;

  return (
    <div className="admin">
      <nav className="a-nav" aria-label="Admin">
        <b>Shop admin</b>
        {LINKS.map(([href, label]) => <a key={href} href={href} className={path === href || (href !== '/admin' && path.startsWith(href)) ? 'on' : ''}>{label}</a>)}
        <a href="/" className="a-site">View shop</a>
      </nav>
      <div className="a-body">{children}</div>
    </div>
  );
}
