'use client';
import { Icon } from './Icons';
import { useCart } from './CartProvider';
import { useWishlist } from '../lib/wishlist';

export default function HeaderIcons() {
  const { cart } = useCart();
  const { list } = useWishlist();
  const n = cart?.itemCount || 0;
  return (
    <div className="hicons">
      <a href="/account" className="hicon" aria-label="Account"><Icon name="user" size={22} /><span>Account</span></a>
      <a href="/wishlist" className="hicon" aria-label={`Wishlist, ${list.length} saved`}>
        <span className="ico"><Icon name="heart" size={22} />{list.length > 0 && <b className="badge">{list.length}</b>}</span><span>Wishlist</span>
      </a>
      <a href="/cart" className="hicon" aria-label={`Cart, ${n} items`}>
        <span className="ico"><Icon name="bag" size={22} />{n > 0 && <b key={n} className="badge">{n}</b>}</span><span>Cart</span>
      </a>
    </div>
  );
}
