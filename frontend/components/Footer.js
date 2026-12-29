import { SHOP } from '../lib/site';

export default function Footer({ categories = [], collections = [] }) {
  return (
    <footer>
      <div className="foot-in">
        <div className="fcols">
          <div><h4>{SHOP.name}</h4><p>Beauty, personal care and health products, sold directly by the shop.</p></div>
          <div><h4>Shop</h4>{[...collections.slice(0, 3), ...categories].slice(0, 7).map((c) => <a key={c.handle} href={collections.includes(c) ? `/?collection=${c.handle}` : `/?category=${c.handle}`}>{c.name}</a>)}</div>
          <div><h4>Help</h4><a href="/account/orders">My orders</a><a href="/wishlist">Wishlist</a><a href="/policies/shipping">Shipping and delivery</a><a href="/policies/returns">Returns and refunds</a><a href="/policies/contact">Contact us</a></div>
          <div><h4>Company</h4><a href="/policies/terms">Terms of use</a><a href="/policies/privacy">Privacy policy</a><a href="/policies/grievance">Grievance officer</a></div>
        </div>
        <p className="small credit">Banner photos by Ela De Pure, Maria Lupan and Shruti Mishra on Unsplash.</p>
        <p className="small fcopy">© {new Date().getFullYear()} {SHOP.name}. All rights reserved.</p>
      </div>
    </footer>
  );
}
