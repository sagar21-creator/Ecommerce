'use client';
import { usePathname } from 'next/navigation';
import { Icon } from './Icons';
import { useCart } from './CartProvider';

export default function BottomNav() {
  const path = usePathname();
  const { cart } = useCart();
  const n = cart?.itemCount || 0;
  const items = [
    ['/', 'Home', 'home', path === '/'],
    ['/#categories', 'Categories', 'grid', false],
    ['/cart', 'Cart', 'bag', path.startsWith('/cart')],
    ['/account', 'Account', 'user', path.startsWith('/account')],
  ];
  return (
    <nav className="bottom" aria-label="Main">
      {items.map(([href, label, icon, on]) => (
        <a key={label} href={href} className={on ? 'on' : ''} aria-current={on ? 'page' : undefined}>
          <span className="ico"><Icon name={icon} size={22} />{label === 'Cart' && n > 0 && <b key={n} className="badge">{n}</b>}</span>
          {label}
        </a>
      ))}
    </nav>
  );
}
