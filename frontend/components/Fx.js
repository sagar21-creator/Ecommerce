'use client';
import { useEffect, useState } from 'react';
import { usePathname } from 'next/navigation';

/** Small page-wide touches: header shadow on scroll, a back-to-top button, and sections that fade in as they scroll into view. */
export default function Fx() {
  const [top, setTop] = useState(false);
  const path = usePathname();

  useEffect(() => {
    const onScroll = () => {
      document.documentElement.classList.toggle('scrolled', window.scrollY > 8);
      setTop(window.scrollY > 900);
    };
    onScroll();
    window.addEventListener('scroll', onScroll, { passive: true });
    return () => window.removeEventListener('scroll', onScroll);
  }, []);

  useEffect(() => {
    if (!('IntersectionObserver' in window) || window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    const io = new IntersectionObserver((es) => es.forEach((e) => { if (e.isIntersecting) { e.target.classList.add('in'); io.unobserve(e.target); } }), { rootMargin: '0px 0px -8% 0px' });
    const els = [...document.querySelectorAll('main .sec, main .tabsec, .assure')].filter((el) => el.getBoundingClientRect().top > window.innerHeight);
    els.forEach((el) => { el.classList.add('rv'); io.observe(el); });
    return () => { io.disconnect(); els.forEach((el) => el.classList.remove('rv', 'in')); };
  }, [path]);

  // Desktop only: primary buttons lean a few pixels toward the pointer
  useEffect(() => {
    if (!window.matchMedia('(hover: hover) and (pointer: fine)').matches || window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    const sel = '.promo-card .copy a, .rbar button, .buy button:not(.sharebtn):not(.ghost)';
    let el = null;
    const move = (e) => {
      const t = e.target.closest?.(sel);
      if (el && el !== t) { el.style.transform = ''; el = null; }
      if (!t) return;
      el = t;
      const r = t.getBoundingClientRect();
      t.style.transform = `translate(${((e.clientX - r.left) / r.width - 0.5) * 8}px, ${((e.clientY - r.top) / r.height - 0.5) * 6}px)`;
    };
    document.addEventListener('mousemove', move, { passive: true });
    return () => document.removeEventListener('mousemove', move);
  }, []);

  return top ? <button className="totop" aria-label="Back to top" onClick={() => window.scrollTo({ top: 0, behavior: 'smooth' })}>↑</button> : null;
}
