'use client';
import { useEffect, useRef, useState } from 'react';
import { Icon } from './Icons';

/** Hamburger button and the slide-out menu with categories, collections and shop info. */
export default function Menu({ categories = [], collections = [] }) {
  const [open, setOpen] = useState(false);
  const button = useRef(null);
  const panel = useRef(null);

  useEffect(() => {
    if (!open) return;
    const onKey = (e) => { if (e.key === 'Escape') setOpen(false); };
    document.addEventListener('keydown', onKey);
    document.body.style.overflow = 'hidden';
    panel.current?.querySelector('a,button')?.focus();
    return () => {
      document.removeEventListener('keydown', onKey);
      document.body.style.overflow = '';
      button.current?.focus();
    };
  }, [open]);

  const close = () => setOpen(false);
  return (
    <>
      <button ref={button} className="iconbtn" aria-label="Open menu" aria-expanded={open} onClick={() => setOpen(true)}>
        <Icon name="menu" size={24} />
      </button>
      <div className={`scrim${open ? ' show' : ''}`} onClick={close} aria-hidden="true" />
      <aside ref={panel} className={`drawer${open ? ' show' : ''}`} aria-label="Menu" aria-hidden={!open} inert={!open}>
        <div className="drawer-head">
          <a href="/" className="logo" onClick={close}>Menu</a>
          <button className="iconbtn" aria-label="Close menu" onClick={close}><Icon name="close" size={22} /></button>
        </div>
        <nav>
          <a href="/" onClick={close}>Home<Icon name="chevron" size={16} /></a>
          <a href="/#all" onClick={close}>All products<Icon name="chevron" size={16} /></a>
          {collections.length > 0 && <h3>Collections</h3>}
          {collections.map((c) => <a key={c.handle} href={`/?collection=${c.handle}`} onClick={close}>{c.name}<Icon name="chevron" size={16} /></a>)}
          {categories.length > 0 && <h3>Categories</h3>}
          {categories.map((c) => <a key={c.handle} href={`/?category=${c.handle}`} onClick={close}>{c.name}<Icon name="chevron" size={16} /></a>)}
          <h3>My account</h3>
          <a href="/wishlist" onClick={close}>Wishlist<Icon name="chevron" size={16} /></a>
          <a href="/help" onClick={close}>Help centre<Icon name="chevron" size={16} /></a>
          <a href="/account/orders" onClick={close}>My orders<Icon name="chevron" size={16} /></a>
          <a href="/cart" onClick={close}>Cart<Icon name="chevron" size={16} /></a>
          <a href="/account" onClick={close}>Sign in or create account<Icon name="chevron" size={16} /></a>
        </nav>
        <p className="drawer-note">Free delivery on bigger orders. Free pickup from the shop. Returns for damaged, expired or not-as-shown items.</p>
      </aside>
    </>
  );
}
