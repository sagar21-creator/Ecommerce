'use client';
import { useMemo, useState } from 'react';

/** Help topics with a search box that filters the questions as you type. */
export default function HelpSearch({ topics }) {
  const [q, setQ] = useState('');
  const words = q.toLowerCase().split(/\s+/).filter(Boolean);
  const shown = useMemo(() => topics.map(([name, items]) => [name, items.filter(([a, b]) => words.every((w) => `${a} ${b}`.toLowerCase().includes(w)))]).filter(([, items]) => items.length), [topics, q]); // eslint-disable-line react-hooks/exhaustive-deps
  return (
    <>
      <input className="helpq" type="search" placeholder="Search help, for example refund or tracking" aria-label="Search help" value={q} onChange={(e) => setQ(e.target.value)} />
      {shown.length === 0 && <p className="muted">Nothing found. Try another word, or email us.</p>}
      {shown.map(([name, items]) => (
        <section key={name} className="helpgrp">
          <h2>{name}</h2>
          <div className="acc">{items.map(([a, b]) => <details key={a} open={words.length > 0}><summary>{a}</summary><p>{b}</p></details>)}</div>
        </section>
      ))}
    </>
  );
}
