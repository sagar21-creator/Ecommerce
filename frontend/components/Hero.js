'use client';
import { useCallback, useEffect, useRef, useState } from 'react';

/** Swipeable offer cards with dots. Moves on by itself until the visitor touches it. */
export default function Hero({ slides }) {
  const track = useRef(null);
  const [i, setI] = useState(0);
  const [paused, setPaused] = useState(false);

  const go = useCallback((n) => {
    const el = track.current;
    if (!el) return;
    const k = (n + slides.length) % slides.length;
    el.scrollTo({ left: el.children[k].offsetLeft - el.children[0].offsetLeft, behavior: 'smooth' });
  }, [slides.length]);

  useEffect(() => {
    if (paused || window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    const t = setInterval(() => go(i + 1), 5000);
    return () => clearInterval(t);
  }, [i, paused, go]);

  const onScroll = () => {
    const el = track.current;
    const w = el.children[0].offsetWidth + 10;
    setI(Math.min(slides.length - 1, Math.max(0, Math.round(el.scrollLeft / w))));
  };

  return (
    <div className="hero" onPointerDown={() => setPaused(true)} onMouseEnter={() => setPaused(true)} onMouseLeave={() => setPaused(false)}
      onFocus={() => setPaused(true)} onBlur={() => setPaused(false)}>
      <div className="promos" ref={track} onScroll={onScroll} aria-label="Offers" tabIndex={0}
        onKeyDown={(e) => { if (e.key === 'ArrowRight') go(i + 1); if (e.key === 'ArrowLeft') go(i - 1); }}>
        {slides.map((s) => (
          <div key={s.title} className={`promo-card ${s.tone}${s.art && !s.art.startsWith('/sample/') ? ' photo' : ''}`}>
            {s.art && <img className="bg" src={s.art} alt="" loading={s.tone === 'winter' ? 'eager' : 'lazy'} referrerPolicy="no-referrer" />}
            <div className="copy"><p>{s.eyebrow}</p><h2>{s.title}</h2>{s.note && <span className="note">{s.note}</span>}<a href={s.href}>{s.cta}</a></div>
            {s.images?.length > 0 && <div className="stack">{s.images.slice(0, 3).map((src) => <img key={src} src={src} alt="" />)}</div>}
          </div>
        ))}
      </div>
      <div className="dots" role="group" aria-label="Choose offer">
        {slides.map((s, k) => <button key={s.title} className={k === i ? 'on' : ''} aria-label={`Offer ${k + 1}`} aria-current={k === i} onClick={() => go(k)} />)}
      </div>
    </div>
  );
}
