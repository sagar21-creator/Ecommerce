import './globals.css';

export const metadata = { title: 'My Shop', description: 'Home, kitchen, desk and everyday accessories.' };
export const viewport = { width: 'device-width', initialScale: 1 };

export default function RootLayout({ children }) {
  return (
    <html lang="en">
      <body>
        <header>
          <a href="/" className="logo">My<span>Shop</span></a>
          <a href="/account" className="acct">Account</a>
          <form action="/" role="search">
            <input type="search" name="q" placeholder="Search products" aria-label="Search products" />
          </form>
        </header>
        <main>{children}</main>
        <nav className="bottom">
          <a href="/">Home</a><a href="/#categories">Categories</a><span>Cart</span><a href="/account">Account</a>
        </nav>
      </body>
    </html>
  );
}
