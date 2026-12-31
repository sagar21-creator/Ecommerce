import './globals.css';
import CartProvider from '../components/CartProvider';
import HeaderIcons from '../components/HeaderIcons';
import PromoStrip from '../components/PromoStrip';
import BottomNav from '../components/BottomNav';
import CartBar from '../components/CartBar';
import { isLive } from '../lib/launch';
import Fx from '../components/Fx';
import Toast from '../components/Toast';
import Menu from '../components/Menu';
import Footer from '../components/Footer';
import CategoryNav from '../components/CategoryNav';
import { Icon } from '../components/Icons';
import { api } from '../lib/api';

import { SITE_URL, SHOP, getDelivery } from '../lib/site';

export const dynamic = 'force-dynamic'; // SITE_URL and the shop details are read when the server runs

export const metadata = {
  metadataBase: new URL(SITE_URL),
  robots: isLive() ? undefined : { index: false, follow: false },
  title: { default: SHOP.name, template: `%s | ${SHOP.name}` },
  description: 'Beauty, personal care and health products, sold directly by the shop.',
  openGraph: { siteName: SHOP.name, type: 'website', locale: 'en_IN' },
};
export const viewport = { width: 'device-width', initialScale: 1, themeColor: '#111111' };

// The menu must still open if the catalog is briefly unreachable
const safe = (path) => api(path).then((r) => r || []).catch(() => []);
const HIDDEN = ['skin-routine'];

export default async function RootLayout({ children }) {
  const [categories, allCollections] = await Promise.all([safe('/api/categories'), safe('/api/collections')]);
  const delivery = await getDelivery();
  const collections = allCollections.filter((c) => !HIDDEN.includes(c.handle));
  return (
    <html lang="en">
      <body>
        <CartProvider>
          <header>
            <Menu categories={categories} collections={collections} />
            <a href="/" className="logo">{SHOP.name}</a>
            <form action="/" role="search" className="hsearch">
              <Icon name="search" size={18} />
              <input type="search" name="q" placeholder="Search for products, brands and more" aria-label="Search products" />
            </form>
            <HeaderIcons />
          </header>
          <PromoStrip />
          <CategoryNav categories={categories} collections={collections} />
          <main>{children}</main>
          <Footer categories={categories} collections={collections} delivery={delivery} />
          <CartBar />
          <Toast />
          <Fx />
          <BottomNav />
          {SHOP.whatsapp && <a className="wa" href={`https://wa.me/${SHOP.whatsapp}`} target="_blank" rel="noopener noreferrer" aria-label="Chat on WhatsApp"><Icon name="chat" size={24} /></a>}
        </CartProvider>
      </body>
    </html>
  );
}
