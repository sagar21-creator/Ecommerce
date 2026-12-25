import './globals.css';
import CartProvider from '../components/CartProvider';
import HeaderCart from '../components/HeaderCart';
import PromoStrip from '../components/PromoStrip';
import BottomNav from '../components/BottomNav';
import CartBar from '../components/CartBar';
import Toast from '../components/Toast';
import { Icon } from '../components/Icons';

export const metadata = { title: 'My Shop', description: 'Home, kitchen, desk and everyday accessories.' };
export const viewport = { width: 'device-width', initialScale: 1 };

export default function RootLayout({ children }) {
  return (
    <html lang="en">
      <body>
        <CartProvider>
          <header>
            <a href="/" className="logo">My<span>Shop</span></a>
            <form action="/" role="search">
              <Icon name="search" size={18} />
              <input type="search" name="q" placeholder="Search for products" aria-label="Search products" />
            </form>
            <a href="/account" className="hacct">Account</a>
            <HeaderCart />
          </header>
          <PromoStrip />
          <main>{children}</main>
          <CartBar />
          <Toast />
          <BottomNav />
        </CartProvider>
      </body>
    </html>
  );
}
