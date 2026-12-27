import { Icon } from './Icons';

export default function Footer({ categories = [], collections = [] }) {
  return (
    <>
      <div className="trustwrap">
        <div className="trust">
          <div><Icon name="shield" size={24} /><b>Secure payments</b><span>Pay in full, or part now and the rest on delivery</span></div>
          <div><Icon name="box" size={24} /><b>Packed on video</b><span>Every parcel is packed with care</span></div>
          <div><Icon name="truck" size={24} /><b>Courier or pickup</b><span>Free pickup from the shop</span></div>
        </div>
      </div>
      <footer>
        <div className="foot-in">
          <div className="fcols">
            <div><h4>MyShop</h4><p>Everyday home, kitchen, desk and accessories, sold directly by the shop.</p></div>
            <div><h4>Shop</h4>{[...collections, ...categories].slice(0, 7).map((c) => <a key={c.handle} href={collections.includes(c) ? `/?collection=${c.handle}` : `/?category=${c.handle}`}>{c.name}</a>)}</div>
            <div><h4>Help</h4><a href="/account/orders">My orders</a><a href="/policies/shipping">Shipping and delivery</a><a href="/policies/returns">Returns and refunds</a><a href="/policies/contact">Contact us</a><a href="/policies/grievance">Grievance officer</a></div>
            <div><h4>Legal</h4><a href="/policies/terms">Terms of use</a><a href="/policies/privacy">Privacy policy</a></div>
          </div>
          <p className="small copy">© {new Date().getFullYear()} MyShop. All rights reserved.</p>
        </div>
      </footer>
    </>
  );
}
