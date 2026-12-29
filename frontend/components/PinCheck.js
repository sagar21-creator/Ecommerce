'use client';
import { useEffect, useState } from 'react';

// Courier is limited to Maharashtra for now (PIN codes 400001 to 445999). Everyone can pick up from the shop.
const inMaharashtra = (pin) => { const n = Number(pin); return n >= 400001 && n <= 445999; };

export default function PinCheck({ states = ['Maharashtra'] }) {
  // Only Maharashtra can be told apart by PIN range. An empty list means courier goes everywhere.
  const covered = (pin) => states.length === 0 || (states.some((x) => x.toLowerCase() === 'maharashtra') && inMaharashtra(pin));
  const [pin, setPin] = useState('');
  const [res, setRes] = useState(null);
  useEffect(() => { try { const s = localStorage.getItem('pin'); if (s) { setPin(s); setRes(covered(s) ? 'yes' : 'no'); } } catch { /* storage blocked */ } }, []);

  function check(e) {
    e.preventDefault();
    if (!/^\d{6}$/.test(pin)) { setRes('bad'); return; }
    setRes(covered(pin) ? 'yes' : 'no');
    try { localStorage.setItem('pin', pin); } catch { /* storage blocked */ }
  }
  return (
    <form className="pin" onSubmit={check}>
      <label htmlFor="pincode">Check delivery</label>
      <div>
        <input id="pincode" inputMode="numeric" maxLength={6} placeholder="Enter 6-digit PIN code" value={pin}
          onChange={(e) => { setPin(e.target.value.replace(/\D/g, '')); setRes(null); }} />
        <button type="submit">Check</button>
      </div>
      {res === 'yes' && <p className="ok" role="status">Courier delivery is available to {pin}. Free pickup is also available.</p>}
      {res === 'no' && <p className="warn" role="status">Courier delivery is not available to {pin} yet. You can pick up from the shop for free.</p>}
      {res === 'bad' && <p className="warn" role="status">Enter a 6-digit PIN code.</p>}
    </form>
  );
}
