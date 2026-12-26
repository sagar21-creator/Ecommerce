import { Icon } from './Icons';

export default function Footer() {
  return (
    <footer>
      <div className="trust">
        <div><Icon name="shield" size={22} /><b>Secure payments</b><span>Pay online or part now, rest on delivery</span></div>
        <div><Icon name="box" size={22} /><b>Packed on video</b><span>Every parcel is packed with care</span></div>
        <div><Icon name="truck" size={22} /><b>Courier or pickup</b><span>Free pickup from the shop</span></div>
      </div>
      <p className="small muted">Returns are accepted only for items that arrive damaged, expired or not as shown. Please record an unboxing video when you open the parcel.</p>
      <p className="small muted">© {new Date().getFullYear()} MyShop</p>
    </footer>
  );
}
