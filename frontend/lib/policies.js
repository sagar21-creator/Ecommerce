import { SHOP } from './site';

const p = (...t) => t;

/** Plain-language policy text. Have a lawyer or CA read it before you start selling. */
export function policies(DELIVERY) {
  const contact = `${SHOP.name}, ${SHOP.address}. Email ${SHOP.email}. Phone ${SHOP.phone}.`;
  return {
    shipping: {
      title: 'Shipping and delivery',
      body: p(
        ['Where we deliver', `${DELIVERY.stateList.length ? `We currently deliver by courier only in ${DELIVERY.states}.` : 'We deliver by courier across India.'} You can also pick up your order from the shop at no cost.`],
        ['Delivery charges', `Delivery is free on orders above Rs. ${DELIVERY.freeAbove.toLocaleString('en-IN')}. Below that, a flat delivery fee of Rs. ${DELIVERY.fee} applies. You see the exact amount at checkout before you pay.`],
        ['Dispatch and time', 'We pack your order after payment is confirmed and hand it to the courier. We email you the courier name and tracking number when it ships. Delivery time depends on the courier and your location, so we do not promise a fixed number of minutes or hours.'],
        ['Cash on delivery', 'Part of the order must be paid online. The rest, up to the limit shown at checkout, can be paid in cash when the parcel arrives.'],
        ['When your parcel arrives', 'Please record a short video while opening the parcel. It helps us sort out any problem quickly.'],
      ),
    },
    returns: {
      title: 'Returns and refunds',
      body: p(
        ['When you can return', 'We accept returns when an item arrives damaged, expired, different from what was shown on our site, or is the wrong item. We do not accept returns for a change of mind, or for items that were used or opened, unless they arrive damaged or expired.'],
        ['How to ask', 'Open your order from My orders, or from the link in your order email, and choose "Return or report a problem" within 3 days of delivery. Add clear photos, and a video of you opening the parcel if you have one. A video makes our decision faster, but we do not reject a genuine claim only because there is no video.'],
        ['What happens next', 'We review your request and email you the decision. If approved, we arrange a refund or a replacement.'],
        ['Refunds', 'Refunds go back to the way you paid (UPI, card or bank) after we approve the request. Cash on delivery amounts are refunded to your bank account or UPI. It usually takes 5 to 7 working days to show in your account.'],
        ['Cancelling an order', cancelText(DELIVERY)],
      ),
    },
    privacy: {
      title: 'Privacy policy',
      body: p(
        ['What we collect', 'Your name, email, phone number, delivery address and order details, so that we can deliver your order and contact you about it. If you create an account, we also keep your password in a protected form. If you sign in with Google, we receive your name and email from Google.'],
        ['Payments', 'Payments are handled by our payment provider. We never see or store your card number, UPI PIN or net banking password.'],
        ['How we use it', 'To process and deliver orders, send order emails, handle returns and refunds, keep the shop secure, and meet legal and tax requirements.'],
        ['Who we share it with', 'Only with those who help us serve you: the courier (name, phone, address), the payment provider, and our email service. We do not sell your data.'],
        ['Cookies', 'We use a cookie to keep you signed in, a cookie to remember your cart, and one to protect forms from misuse. We do not use advertising cookies at this time.'],
        ['Your choices', `You can ask to see, correct or delete your data by writing to ${SHOP.email}. We keep order records for as long as the law requires.`],
        ['Contact', contact],
      ),
    },
    terms: {
      title: 'Terms of use',
      body: p(
        ['About these terms', `By using this site and placing an order, you agree to these terms. The shop is run by ${SHOP.name}.`],
        ['Prices and availability', 'Prices are in Indian rupees. We try to keep prices and stock correct. If an item is wrongly priced or out of stock, we may cancel the order and refund anything you paid.'],
        ['Orders', 'An order is confirmed when we email you a confirmation. Unpaid orders are cancelled automatically after a short time.'],
        ['Your account', 'Keep your password private. You are responsible for what happens under your account.'],
        ['Returns and refunds', 'These are covered in our Returns and refunds policy.'],
        ['Product information', 'Pictures and descriptions are as accurate as we can make them. Colours may look different on your screen.'],
        ['Law', 'These terms follow the laws of India. Disputes fall under the courts of the place where the shop is located.'],
        ['Contact', contact],
      ),
    },
    contact: {
      title: 'Contact us',
      body: p(
        ['Write or call us', contact],
        ['Order problems', 'Please include your order number. We reply within 2 working days.'],
      ),
    },
    grievance: {
      title: 'Grievance officer',
      body: p(
        ['Complaints', `If you have a complaint about an order, a product or this site, write to our grievance officer: ${SHOP.officer}, ${SHOP.email}, ${SHOP.phone}.`],
        ['Our promise', 'We acknowledge your complaint within 48 hours and aim to resolve it within one month.'],
        ['Address', SHOP.address],
      ),
    },
  };
}

/** The cancellation rule in words, from the live shop settings. */
export function cancelText(d) {
  const charge = d.cancelPct > 0 || d.cancelMin > 0
    ? ` If you cancel a paid order, we keep a cancellation charge of ${[d.cancelPct > 0 && `${d.cancelPct}% of the amount paid`, d.cancelMin > 0 && `Rs ${d.cancelMin}`].filter(Boolean).join(d.cancelPct > 0 && d.cancelMin > 0 ? ', or ' : '')}${d.cancelPct > 0 && d.cancelMin > 0 ? ', whichever is more' : ''}, and send the rest back to you by UPI.`
    : ' There is no charge for cancelling, and the full amount is sent back to you by UPI.';
  return `An unpaid order can be cancelled at any time from the order page. A paid order can be cancelled from the order page within ${d.cancelHours} hours of ordering, as long as it has not been packed.${charge} After ${d.cancelHours} hours, or once the order is packed or shipped, it cannot be cancelled. If the item arrives damaged, expired or not as shown, use the return process instead. If we cancel an order (for example, an item is out of stock), you get everything back with no charge.`;
}
