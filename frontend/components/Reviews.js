'use client';
import { useEffect, useState } from 'react';
import Stars from './Stars';
import { send } from '../lib/csrf';

const day = (d) => new Date(d).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' });

export default function Reviews({ handle }) {
  const [data, setData] = useState(null);
  const [rating, setRating] = useState(0);
  const [msg, setMsg] = useState('');
  const [busy, setBusy] = useState(false);
  const [sent, setSent] = useState(false);
  const load = () => fetch(`/api/products/${handle}/reviews`, { cache: 'no-store' }).then((r) => (r.ok ? r.json() : null)).then(setData).catch(() => {});
  useEffect(() => { load(); }, [handle]);

  async function submit(e) {
    e.preventDefault();
    if (!rating) { setMsg('Tap a star to rate.'); return; }
    const f = new FormData(e.target);
    setBusy(true); setMsg('');
    const res = await send(`/api/products/${handle}/reviews`, 'POST', { rating, title: f.get('title'), body: f.get('body') });
    setBusy(false);
    if (res.ok) { setSent(true); return; }
    const j = await res.json().catch(() => ({}));
    setMsg(j.message || j.detail || 'Could not send your review. Please try again.');
  }

  if (!data) return null;
  const max = Math.max(1, ...data.stars);
  return (
    <section className="sec reviews" id="reviews">
      <div className="sechead"><div><h2>Customer reviews</h2></div></div>
      {data.count > 0 ? (
        <div className="rsum">
          <div className="ravg"><strong>{data.average.toFixed(1)}</strong><Stars value={data.average} size={18} /><span className="muted small">{data.count} {data.count === 1 ? 'review' : 'reviews'}</span></div>
          <ul className="rdist">{[5, 4, 3, 2, 1].map((s) => (
            <li key={s}><span>{s}★</span><i><b style={{ width: `${(data.stars[s - 1] / max) * 100}%` }} /></i><span>{data.stars[s - 1]}</span></li>
          ))}</ul>
        </div>
      ) : <p className="muted">No reviews yet.</p>}

      {sent ? <p className="rthanks" role="status">Thank you. Your review will show here once the shop approves it.</p>
        : data.canReview ? (
          <form className="rform" onSubmit={submit}>
            <h3>Write a review</h3>
            <div className="rpick" role="radiogroup" aria-label="Your rating">
              {[1, 2, 3, 4, 5].map((n) => <button type="button" key={n} role="radio" aria-checked={rating === n} aria-label={`${n} star${n > 1 ? 's' : ''}`} className={n <= rating ? 'on' : ''} onClick={() => setRating(n)}>★</button>)}
            </div>
            <input name="title" placeholder="Headline (optional)" maxLength={100} aria-label="Headline" />
            <textarea name="body" placeholder="What did you like or not like?" rows={4} required minLength={5} maxLength={1500} aria-label="Your review" />
            <button disabled={busy}>{busy ? 'Sending…' : 'Submit review'}</button>
            {msg && <p role="alert" className="rerr">{msg}</p>}
          </form>
        ) : data.reviewed ? <p className="muted small">You have reviewed this product.</p>
          : <p className="muted small">Customers who have received this product can review it. <a href="/account">Sign in</a> to check.</p>}

      <ul className="rlist">{data.items.map((r) => (
        <li key={r.id}>
          <div><Stars value={r.rating} /> <b>{r.title}</b></div>
          <p>{r.body}</p>
          <span className="muted small">{r.author} · {day(r.createdAt)} · Verified buyer</span>
        </li>
      ))}</ul>
    </section>
  );
}
