'use client';
import { useEffect, useState } from 'react';
import { send } from '../../../lib/csrf';

export default function Verify() {
  const [state, setState] = useState('working');

  useEffect(() => {
    const token = new URLSearchParams(location.search).get('token') || '';
    send('/api/auth/verify', 'POST', { token })
      .then((r) => setState(r.ok ? 'ok' : 'bad'))
      .catch(() => setState('bad'));
  }, []);

  return (
    <div className="auth">
      <h1>Confirm email</h1>
      {state === 'working' && <p>Checking your link…</p>}
      {state === 'ok' && <p role="status">Your email is confirmed. <a href="/account">Go to your account</a></p>}
      {state === 'bad' && <p role="alert">This link has expired or was already used.</p>}
    </div>
  );
}
