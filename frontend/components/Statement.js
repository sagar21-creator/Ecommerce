'use client';
import { useEffect, useRef, useState } from 'react';

function Count({ to }) {
  const ref = useRef(null);
  const [n, setN] = useState(to); // real value at rest; counts up from zero when scrolled into view
  useEffect(() => {
    const el = ref.current;
    if (!el || !('IntersectionObserver' in window) || window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    if (el.getBoundingClientRect().top < window.innerHeight) return;
    setN(0);
    const io = new IntersectionObserver(([e]) => {
      if (!e.isIntersecting) return;
      io.disconnect();
      const t0 = performance.now();
      const tick = (t) => { const k = Math.min(1, (t - t0) / 900); setN(Math.round(to * (1 - (1 - k) ** 3))); if (k < 1) requestAnimationFrame(tick); };
      requestAnimationFrame(tick);
    }, { threshold: 0.6 });
    io.observe(el);
    return () => io.disconnect();
  }, [to]);
  return <strong ref={ref}>{n}</strong>;
}

/** Big editorial line plus counts taken from the real catalogue. */
export default function Statement({ stats }) {
  return (
    <section className="statement">
      <p className="big">Beauty and health, <mark>straight from the shop</mark> to your door.</p>
      <dl>{stats.filter((s) => s.n > 0).map((s) => <div key={s.label}><dt><Count to={s.n} /></dt><dd>{s.label}</dd></div>)}</dl>
    </section>
  );
}
