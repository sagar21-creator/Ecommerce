'use client';
import { useEffect, useState } from 'react';
import { usePathname } from 'next/navigation';

const LINKS = [['/admin', 'Dashboard', true], ['/admin/orders', 'Orders'], ['/admin/returns', 'Returns'], ['/admin/payments', 'Payments', true],
  ['/admin/products', 'Products', true], ['/admin/inventory', 'Inventory', true], ['/admin/customers', 'Customers', true], ['/admin/reports', 'Reports', true], ['/admin/banners', 'Banners', true], ['/admin/reviews', 'Reviews', true], ['/admin/collections', 'Collections', true], ['/admin/coupons', 'Coupons', true], ['/admin/settings', 'Settings', true], ['/admin/activity', 'Activity', true], ['/admin/staff', 'Staff', true]];
const OWNER_ONLY = ['/admin', '/admin/products', '/admin/inventory', '/admin/customers', '/admin/reports', '/admin/banners', '/admin/reviews', '/admin/collections', '/admin/coupons', '/admin/settings', '/admin/activity', '/admin/staff', '/admin/payments'];

export default function AdminShell({ children }) {
  const [me, setMe] = useState(undefined);
  const path = usePathname();
  useEffect(() => {
    fetch('/api/auth/me').then((r) => (r.ok ? r.json() : null)).then(setMe).catch(() => setMe(null));
  }, []);

  if (path === '/admin/login') return <div className="admin">{children}</div>;
  if (me === undefined) return <div className="admin"><p className="muted">Loading…</p></div>;
  if (!me) return <div className="admin"><div className="a-card"><h1>Admin</h1><p>Please sign in with your owner or staff account.</p><a className="btn inline" href="/admin/login">Sign in</a></div></div>;
  if (!['OWNER', 'STAFF'].includes(me.role)) return <div className="admin"><div className="a-card"><h1>No access</h1><p>This account is not a shop owner or staff account.</p><a className="btn inline" href="/">Back to the shop</a></div></div>;

  const owner = me.role === 'OWNER';
  if (!owner && (path === '/admin' || OWNER_ONLY.some((p) => p !== '/admin' && path.startsWith(p)))) {
    if (typeof window !== 'undefined') window.location.replace('/admin/orders');
    return <div className="admin"><p className="muted">Loading…</p></div>;
  }

  return (
    <div className="admin">
      <nav className="a-nav" aria-label="Admin">
        <b>Shop admin</b>
        {LINKS.filter(([, , ownerOnly]) => owner || !ownerOnly).map(([href, label]) => <a key={href} href={href} className={path === href || (href !== '/admin' && path.startsWith(href)) ? 'on' : ''}>{label}</a>)}
        <a href="/" className="a-site">View shop</a>
        <span className="muted small">{me.name} ({owner ? 'Owner' : 'Staff'})</span>
      </nav>
      <div className="a-body">{children}</div>
    </div>
  );
}
