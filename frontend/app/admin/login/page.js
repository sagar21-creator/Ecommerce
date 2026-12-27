'use client';
import { useState } from 'react';

const csrf = () => decodeURIComponent(document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)?.[1] || '');

export default function AdminLogin() {
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(e) {
    e.preventDefault();
    const f = Object.fromEntries(new FormData(e.target));
    setBusy(true); setError('');
    try {
      if (!csrf()) await fetch('/api/auth/providers');
      const res = await fetch('/api/auth/login', {
        method: 'POST', headers: { 'X-XSRF-TOKEN': csrf() }, body: new URLSearchParams({ email: f.email, password: f.password }),
      });
      if (!res.ok) { setError('Email or password is wrong. After many tries, wait 15 minutes.'); return; }
      const me = await fetch('/api/auth/me').then((r) => r.json());
      if (me.role === 'OWNER') window.location.replace('/admin');
      else if (me.role === 'STAFF') window.location.replace('/admin/orders');
      else {
        await fetch('/api/auth/logout', { method: 'POST', headers: { 'X-XSRF-TOKEN': csrf() } });
        setError('This account is not a shop owner or staff account.');
      }
    } catch {
      setError('Could not reach the server. Try again.');
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="a-card" style={{ maxWidth: 380, margin: '60px auto' }}>
      <h1>Shop admin</h1>
      <p className="muted">For the owner and staff only.</p>
      <form className="a-form" onSubmit={submit}>
        <label>Email<input name="email" type="email" autoComplete="email" required /></label>
        <label>Password<input name="password" type="password" autoComplete="current-password" required maxLength={72} /></label>
        <button className="a-btn" disabled={busy}>Sign in</button>
      </form>
      {error && <p className="a-error" role="alert">{error}</p>}
      <p className="small"><a href="/account/forgot">Forgot password?</a></p>
    </div>
  );
}
