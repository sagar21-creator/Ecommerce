'use client';
import { useEffect, useState } from 'react';

const csrf = () => decodeURIComponent(document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)?.[1] || '');
const post = (url, body, type) => fetch(url, {
  method: 'POST', body,
  headers: { 'X-XSRF-TOKEN': csrf(), ...(type && { 'Content-Type': type }) },
});

export default function Account() {
  const [me, setMe] = useState(undefined);
  const [mode, setMode] = useState('login');
  const [google, setGoogle] = useState(false);
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);

  async function load() {
    try {
      const res = await fetch('/api/auth/me');
      setMe(res.ok ? await res.json() : null);
    } catch {
      setMe(null);
    }
  }

  useEffect(() => {
    load();
    fetch('/api/auth/providers').then((r) => r.json()).then((p) => setGoogle(p.google)).catch(() => {});
    if (location.search.includes('error=google')) setMessage('Google sign-in did not work. Please try again.');
  }, []);

  async function submit(e) {
    e.preventDefault();
    const f = Object.fromEntries(new FormData(e.target));
    setBusy(true);
    setMessage('');
    try {
      if (mode === 'register') {
        const res = await post('/api/auth/register', JSON.stringify({ ...f, acceptTerms: f.acceptTerms === 'on' }), 'application/json');
        if (!res.ok) {
          setMessage(res.status === 409 ? 'This email already has an account. Sign in instead.' : 'Check your details and try again.');
          return;
        }
      }
      const res = await post('/api/auth/login', new URLSearchParams({ email: f.email, password: f.password }));
      if (res.ok) await load();
      else setMessage('Email or password is wrong. After many tries, wait 15 minutes.');
    } catch {
      setMessage('Could not reach the server. Try again.');
    } finally {
      setBusy(false);
    }
  }

  async function logout() {
    await post('/api/auth/logout');
    await load();
  }

  if (me === undefined) return <p>Loading…</p>;
  if (me) {
    return (
      <div className="auth">
        <h1>Hello, {me.name}</h1>
        <p className="muted">{me.email}</p>
        <p><a className="btn inline" href="/account/orders">My orders</a> <a className="btn inline" href="/account/addresses">Saved addresses</a></p>
        {me.role !== 'CUSTOMER' && <p><a href="/admin/login">Open admin panel</a></p>}
        <button onClick={logout}>Sign out</button>
      </div>
    );
  }
  const register = mode === 'register';
  return (
    <div className="auth">
      <h1>{register ? 'Create account' : 'Sign in'}</h1>
      {google && <a className="google" href="/oauth2/authorization/google">Continue with Google</a>}
      <form onSubmit={submit}>
        {register && <input name="name" placeholder="Name" aria-label="Name" autoComplete="name" required maxLength={100} />}
        <input name="email" type="email" placeholder="Email" aria-label="Email" autoComplete="email" required />
        <input name="password" type="password" placeholder="Password (8 or more characters)" aria-label="Password"
          autoComplete={register ? 'new-password' : 'current-password'} required minLength={8} maxLength={72} />
        {register && <label><input type="checkbox" name="acceptTerms" required /> I accept the terms and privacy policy</label>}
        <button disabled={busy}>{register ? 'Create account' : 'Sign in'}</button>
      </form>
      <p role="alert">{message}</p>
      {!register && <p><a href="/account/forgot">Forgot password?</a></p>}
      <button className="link" onClick={() => { setMode(register ? 'login' : 'register'); setMessage(''); }}>
        {register ? 'I already have an account' : 'Create a new account'}
      </button>
    </div>
  );
}
