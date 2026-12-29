'use client';
import { useWishlist } from '../lib/wishlist';
import { Icon } from './Icons';

export default function WishButton({ handle, className = 'wish' }) {
  const { has, toggle } = useWishlist();
  const on = has(handle);
  return (
    <button className={`${className}${on ? ' on' : ''}`} aria-pressed={on} aria-label={on ? 'Remove from wishlist' : 'Save to wishlist'}
      onClick={(e) => { e.preventDefault(); toggle(handle); }}>
      <Icon name="heart" size={18} />
    </button>
  );
}
