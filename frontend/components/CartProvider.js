'use client';
import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import * as api from '../lib/cart';

const Ctx = createContext(null);
export const useCart = () => useContext(Ctx);

/** One shared copy of the cart, so every button, badge and bar on the page stays in step. */
export default function CartProvider({ children }) {
  const [cart, setCart] = useState(null);
  const [busy, setBusy] = useState(false);
  const [toast, setToast] = useState('');
  const timer = useRef(null);

  const say = useCallback((message) => {
    setToast(message);
    clearTimeout(timer.current);
    timer.current = setTimeout(() => setToast(''), 3500);
  }, []);

  const reload = useCallback(
    () => fetch('/api/cart').then((r) => (r.ok ? r.json() : null)).then((c) => c && setCart(c)).catch(() => {}),
    [],
  );
  useEffect(() => { reload(); }, [reload]);

  const run = useCallback(async (action) => {
    setBusy(true);
    try {
      setCart(await action());
      return null;
    } catch (e) {
      return e.message;
    } finally {
      setBusy(false);
    }
  }, []);
  const quiet = useCallback(async (action) => {
    const error = await run(action);
    if (error) say(error);
    return error;
  }, [run, say]);

  const value = useMemo(() => ({
    cart, busy, toast, say, reload,
    qtyOf: (variantId) => cart?.lines.find((l) => l.variantId === variantId)?.quantity || 0,
    add: (id) => quiet(() => api.addItem(id)),
    setQty: (id, q) => quiet(() => api.setQuantity(id, q)),
    remove: (id) => quiet(() => api.removeItem(id)),
    coupon: (code) => run(() => api.applyCoupon(code)),      // returns the error text, so the cart page can show it
    removeCoupon: () => quiet(api.removeCoupon),
  }), [cart, busy, toast, say, reload, run, quiet]);

  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}
