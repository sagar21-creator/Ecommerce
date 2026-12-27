import './globals.css';
import CartProvider from '../components/CartProvider';
import HeaderCart from '../components/HeaderCart';
import PromoStrip from '../components/PromoStrip';
import BottomNav from '../components/BottomNav';
import CartBar from '../components/CartBar';
import Toast from '../components/Toast';
import Menu from '../components/Menu';
import Footer from '../components/Footer';
import CategoryNav from '../components/CategoryNav';
import { Icon } from '../components/Icons';
import { api } from '../lib/api';

import { SITE_URL, SHOP } from '../lib/site';

export const metadata = {
  metadataBase: new URL(SITE_URL),
  title: { default: SHOP.name, template: `%s | ${SHOP.name}` },
  description: 'Beauty, personal care and health products, sold directly by the shop.',
  openGraph: { siteName: SHOP.name, type: 'website', locale: 'en_IN' },
};
export const viewport = { width: 'device-width', initialScale: 1, themeColor: '#141414' };

// The menu must still open if the catalog is briefly unreachable
const safe = (path) => api(path).then((r) => r || []).catch(() => []);

export default async function RootLayout({ children }) {
  const [categories, collections] = await Promise.all([safe('/api/categories'), safe('/api/collections')]);
  return (
    <html lang="en">
      <body>
        <CartProvider>
          <header>
            <Menu categories={categories} collections={collections} />
            <a href="/" className="logo">My<span>Shop</span></a>
            <form action="/" role="search">
              <Icon name="search" size={18} />
              <input type="search" name="q" placeholder="Search for products" aria-label="Search products" />
            </form>
            <a href="/account" className="hacct">Account</a>
            <HeaderCart />
          </header>
          <PromoStrip />
          <CategoryNav categories={categories} collections={collections} />
          <main>{children}</main>
          <Footer categories={categories} collections={collections} />
          <CartBar />
          <Toast />
          <BottomNav />
        </CartProvider>
      </body>
    </html>
  );
}
