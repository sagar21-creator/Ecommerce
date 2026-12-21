import './globals.css';

export const metadata = { title: 'My Shop', description: 'Online store' };
export const viewport = { width: 'device-width', initialScale: 1 };

export default function RootLayout({ children }) {
  return (
    <html lang="en">
      <body>
        <header>My Shop</header>
        <main>{children}</main>
        <nav>
          <a href="/">Home</a><span>Categories</span><span>Cart</span><span>Account</span>
        </nav>
      </body>
    </html>
  );
}
