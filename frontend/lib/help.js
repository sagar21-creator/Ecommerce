import { SHOP } from './site';

const inr = (n) => `₹${Number(n).toLocaleString('en-IN')}`;

/** Help centre answers. Numbers come from the live shop settings so they never disagree with checkout. */
export function helpTopics(d) {
  const where = d.stateList.length ? `We courier to ${d.states}. Customers in other places can pick up from the shop.` : 'We courier across India.';
  return [
    ['Orders and delivery', [
      ['Can I cancel my order?', cancelText(d)],
      ['How long will my order take?', 'We pack your order and hand it to the courier as soon as it is confirmed. You get an email with the courier name and tracking number when it ships. We do not promise delivery in minutes. Your order page shows the latest status.'],
      ['Where do you deliver?', `${where} At checkout you choose courier or pickup.`],
      ['How much is delivery?', `Delivery is free on orders above ${inr(d.freeAbove)}. Below that, delivery costs ${inr(d.fee)}. Pickup from the shop is always free.`],
      ['Can I pick up my order?', 'Yes. Choose Pickup at checkout. We email you when it is ready, and the address is in that email and in the pickup section of your order.'],
      ['How do I track my order?', 'Open My orders, or use the link in your order email. If you ordered as a guest, that email link is the way in. When the order ships, the page shows a tracking link.'],
      ['Can I change my address after ordering?', `Write to us at ${SHOP.email} with your order number before it ships. After it ships we cannot change it.`],
    ]],
    ['Payment', [
      ['Which payment methods do you accept?', 'You can pay online by UPI, card or net banking' + (d.cod ? ', or pay part online and the rest in cash on delivery.' : '.') + ' We never see or store your card number or UPI PIN.'],
      ...(d.cod ? [['How does cash on delivery work?', `Pay at least ${d.codMinPct}% of the order online. The rest is paid in cash when the parcel arrives. Cash on delivery is available on orders up to ${inr(d.codMax)}.`]] : []),
      ['Is my payment safe?', 'Payments are handled by a licensed payment provider on its own secure page. We only receive a confirmation that the payment worked.'],
      ['I paid but my order shows unpaid.', `Wait a few minutes and refresh the order page. If it still shows unpaid, write to us at ${SHOP.email} with your order number and the payment reference from your bank or UPI app.`],
    ]],
    ['Returns and refunds', [
      ['What can I return?', 'We accept returns only when an item arrives damaged, expired, not as shown on our site, or is the wrong item. We cannot accept returns for a change of mind or for items that were used or opened, unless they arrived damaged or expired.'],
      ['How long do I have?', 'Report the problem within 3 days of delivery. Open the order and choose "Return or report a problem".'],
      ['Do I need a video?', 'Please record a short video while opening the parcel and add clear photos. It helps us decide faster. We do not reject a genuine claim only because there is no video.'],
      ['When will I get my refund?', 'After we approve the request, the refund goes back the way you paid. It usually shows in your account in 5 to 7 working days.'],
    ]],
    ['Products', [
      ['Are the products genuine?', 'We buy products and sell them directly to you. Every product page shows the brand and what is in the pack. Check the batch and expiry on the pack when you receive it. If anything looks wrong, report it with photos.'],
      ['How do I check the expiry date?', 'The expiry date or "use within" period is printed on the pack. If a product arrives expired, report it within 3 days for a return.'],
      ['Which product is right for my skin or hair?', 'Product pages list who each product is meant for. We cannot give medical advice. If you have a skin condition, allergies or are pregnant, check with a doctor before trying a new product, and do a patch test first.'],
    ]],
    ['Your account', [
      ['Do I need an account to order?', 'No. You can check out as a guest. An account lets you see all your orders, save addresses and keep a wishlist.'],
      ['I forgot my password.', 'On the sign-in page choose "Forgot password?" and enter your email. We send a link that works for one hour.'],
      ['Can I sign in with Google?', 'Yes, if you choose Google on the sign-in page.'],
    ]],
    ['Contact us', [
      ['How can I reach you?', `Email ${SHOP.email}` + (SHOP.phone && !SHOP.phone.startsWith('[') ? `, or call ${SHOP.phone}.` : '.') + ' Please include your order number so we can help faster.'],
    ]],
  ];
}
