'use client';
import { useEffect, useState } from 'react';
import { send } from '../../../lib/csrf';

export default function Verify() {
  const [token, setToken] = useState('');
  const [password, setPassword] = useState('');
  const [state, setState] = useState('form');
  const [error, setError] = useState('');

  useEffect(() => { setToken(new URLSearchParams(location.search).get('token') || ''); }, []);

  async function submit(e) {
    e.preventDefault();
    setState('working'); setError('');
    try {
      const r = await send('/api/auth/verify', 'POST', { token, password });
      if (r.ok) { setState('ok'); return; }
      const j = await r.json().catch(() => ({}));
      setError(j.detail || 'This link has expired or was already used.');
    } catch { setError('Could not reach the server. Try again.'); }
    setState('form');
  }

  return (
    <div className="auth">
      <h1>Confirm email</h1>
      {state === 'ok' ? (
        <p role="status">Your email is confirmed. <a href="/account">Go to your account</a></p>
      ) : (
        <form onSubmit={submit}>
          <p>Enter the password you chose when you signed up to confirm this email.</p>
          <label htmlFor="vpw">Password</label>
          <input id="vpw" type="password" autoComplete="current-password" required value={password} onChange={(e) => setPassword(e.target.value)} />
          {error && <p role="alert">{error}</p>}
          <button className="btn" disabled={state === 'working' || !token}>{state === 'working' ? 'Checking…' : 'Confirm email'}</button>
        </form>
      )}
    </div>
  );
}
