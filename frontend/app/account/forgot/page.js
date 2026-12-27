'use client';
import { useState } from 'react';
import { send } from '../../../lib/csrf';

export default function Forgot() {
  const [done, setDone] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setError('');
    try {
      const res = await send('/api/auth/forgot', 'POST', { email: new FormData(e.target).get('email') });
      if (res.ok) setDone(true);
      else setError('Enter a valid email address.');
    } catch {
      setError('Could not reach the server. Try again.');
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="auth">
      <h1>Forgot password</h1>
      {done ? (
        <p role="status">If an account with a password exists for this email, we have sent a link. It works for 1 hour. Check your spam folder too.</p>
      ) : (
        <form onSubmit={submit}>
          <p className="muted">Enter your email and we will send you a link to choose a new password.</p>
          <input name="email" type="email" placeholder="Email" aria-label="Email" autoComplete="email" required />
          <button disabled={busy}>Send link</button>
          <p role="alert">{error}</p>
        </form>
      )}
      <p><a href="/account">Back to sign in</a></p>
    </div>
  );
}
