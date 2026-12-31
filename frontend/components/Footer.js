import { SHOP } from '../lib/site';

const promises = (d) => [
  ['✓', 'Genuine products'],
  ['₹', `Free delivery above ₹${d.freeAbove.toLocaleString('en-IN')}`],
  ['↺', 'Easy returns for damaged items'],
  ['🔒', 'Secure checkout'],
];

export default function Footer({ categories = [], collections = [], delivery }) {
  const links = [...collections.slice(0, 3), ...categories].slice(0, 7);
  return (
    <footer>
      <div className="foot-in">
        <div className="fpromise">
          {promises(delivery).map(([i, t]) => <div key={t}><i aria-hidden="true">{i}</i><span>{t}</span></div>)}
        </div>
        <div className="foot-top">
          <div className="fbrand">
            <div className="logo">{SHOP.name}<b>.</b></div>
            <p>Beauty, personal care and health products, sold directly by the shop.</p>
            <div className="fcta">
              {SHOP.whatsapp && <a className="fwa" href={`https://wa.me/${SHOP.whatsapp}`}>Chat on WhatsApp</a>}
              <a href="/policies/contact">Contact us</a>
              <a href="/account/orders">Track order</a>
            </div>
          </div>
          <div className="fcols">
            <div><h4>Shop</h4>{links.map((c) => <a key={c.handle} href={collections.includes(c) ? `/?collection=${c.handle}` : `/?category=${c.handle}`}>{c.name}</a>)}</div>
            <div><h4>Help</h4><a href="/account/orders">My orders</a><a href="/wishlist">Wishlist</a><a href="/brands">Brands</a><a href="/help">Help centre</a><a href="/ingredients">Ingredient guide</a><a href="/policies/shipping">Shipping and delivery</a><a href="/policies/returns">Returns and refunds</a></div>
            <div><h4>Company</h4><a href="/policies/terms">Terms of use</a><a href="/policies/privacy">Privacy policy</a><a href="/policies/grievance">Grievance officer</a></div>
          </div>
        </div>
        <div className="fbase">
          <p>© {new Date().getFullYear()} {SHOP.name}. All rights reserved.</p>
          <p>Banner photos by Ela De Pure, Maria Lupan and Shruti Mishra on Unsplash.</p>
        </div>
      </div>
    </footer>
  );
}
