'use client';
import { useEffect, useState } from 'react';
import { usePathname } from 'next/navigation';
import { GROUPS } from '../../lib/adminNav.mjs';

const OWNER_ONLY = ['/admin', '/admin/products', '/admin/inventory', '/admin/customers', '/admin/reports', '/admin/banners', '/admin/reviews', '/admin/collections', '/admin/coupons', '/admin/settings', '/admin/activity', '/admin/staff', '/admin/payments'];

export default function AdminShell({ children }) {
  const [me, setMe] = useState(undefined);
  const [open, setOpen] = useState(false);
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

  const isOn = (href) => path === href || (href !== '/admin' && path.startsWith(href));
  async function signOut() {
    const m = document.cookie.match(/XSRF-TOKEN=([^;]+)/);
    await fetch('/api/auth/logout', { method: 'POST', headers: { 'X-XSRF-TOKEN': m ? decodeURIComponent(m[1]) : '' } }).catch(() => {});
    window.location.href = '/admin/login';
  }

  return (
    <div className="admin a-shell">
      <div className="a-top">
        <button className="a-menu" aria-expanded={open} aria-controls="a-side" onClick={() => setOpen(!open)}>{open ? 'Close' : 'Menu'}</button>
        <b>Shop admin</b>
        <a href="/" className="a-site">View shop</a>
      </div>
      <nav id="a-side" className={`a-side${open ? ' open' : ''}`} aria-label="Admin" onClick={() => setOpen(false)}>
        <div className="a-brand"><b>Shop admin</b><span className="small">{me.name} · {owner ? 'Owner' : 'Staff'}</span></div>
        {GROUPS.map(([title, links]) => {
          const shown = links.filter(([, , ownerOnly]) => owner || !ownerOnly);
          if (shown.length === 0) return null;
          return (
            <div className="a-group" key={title}>
              <p className="a-gt">{title}</p>
              {shown.map(([href, label]) => <a key={href} href={href} className={isOn(href) ? 'on' : ''} aria-current={isOn(href) ? 'page' : undefined}>{label}</a>)}
            </div>
          );
        })}
        <div className="a-group a-foot">
          <a href="/">View shop</a>
          <button onClick={signOut}>Sign out</button>
        </div>
      </nav>
      <div className="a-body">{children}</div>
    </div>
  );
}
