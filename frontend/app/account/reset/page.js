'use client';
import { useState } from 'react';
import { send } from '../../../lib/csrf';

export default function Reset() {
  const [state, setState] = useState('form');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  async function submit(e) {
    e.preventDefault();
    const token = new URLSearchParams(location.search).get('token') || '';
    const password = new FormData(e.target).get('password');
    setBusy(true);
    setError('');
    try {
      const res = await send('/api/auth/reset', 'POST', { token, password });
      if (res.ok) setState('done');
      else setError('This link has expired or was already used. Ask for a new one.');
    } catch {
      setError('Could not reach the server. Try again.');
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="auth">
      <h1>Choose a new password</h1>
      {state === 'done' ? (
        <p role="status">Your password is changed and you are signed out everywhere. <a href="/account">Sign in</a></p>
      ) : (
        <form onSubmit={submit}>
          <input name="password" type="password" placeholder="New password (8 or more characters)" aria-label="New password"
            autoComplete="new-password" required minLength={8} maxLength={72} />
          <button disabled={busy}>Change password</button>
          <p role="alert">{error}</p>
          <p><a href="/account/forgot">Ask for a new link</a></p>
        </form>
      )}
    </div>
  );
}
