import { Icon } from './Icons';
import { SHOP } from '../lib/site';

/** Plain statements about how the shop works. Only claim what the shop actually does. */
export default function Trust() {
  return (
    <section className="assure" aria-label="Why buy from us">
      <div><Icon name="shield" size={22} /><b>Sold by {SHOP.name}</b><span>Bought and shipped directly by the shop</span></div>
      <div><Icon name="box" size={22} /><b>Sealed and packed</b><span>Open the parcel on video for easy claims</span></div>
      <div><Icon name="undo" size={22} /><b>Fair returns</b><span>Damaged, expired or not as shown</span></div>
      <div><Icon name="truck" size={22} /><b>Pickup or courier</b><span>Free pickup from the shop</span></div>
    </section>
  );
}
