// What the customer sees for each order status, in one place.
export const CUSTOMER_LABEL = {
  PENDING_PAYMENT: 'Waiting for payment', PLACED: 'Confirmed', PACKED: 'Packed', SHIPPED: 'On the way',
  READY_FOR_PICKUP: 'Ready for pickup', DELIVERED: 'Delivered', CANCELLED: 'Cancelled', RETURNED: 'Returned',
};

export const CUSTOMER_HELP = {
  PENDING_PAYMENT: 'We will confirm your order as soon as we see your payment.',
  PLACED: 'Payment received. We are getting your order ready.',
  PACKED: 'Your order is packed and waiting for the courier.',
  SHIPPED: 'Your parcel is with the courier.',
  READY_FOR_PICKUP: 'Come to the shop with your pickup code.',
  DELIVERED: 'Delivered. If something is wrong, report it within the return window.',
  CANCELLED: 'This order was cancelled. If you paid, the money is returned to you by UPI.',
  RETURNED: 'This order was returned.',
};

/** The steps shown as a progress line, depending on how the order is delivered. */
export function steps(delivery) {
  return delivery === 'PICKUP'
    ? [['PENDING_PAYMENT', 'Payment'], ['PLACED', 'Confirmed'], ['PACKED', 'Packed'], ['READY_FOR_PICKUP', 'Ready'], ['DELIVERED', 'Collected']]
    : [['PENDING_PAYMENT', 'Payment'], ['PLACED', 'Confirmed'], ['PACKED', 'Packed'], ['SHIPPED', 'On the way'], ['DELIVERED', 'Delivered']];
}

/** Index of the current step, or -1 for cancelled and returned orders. */
export const stepIndex = (status, delivery) => steps(delivery).findIndex(([k]) => k === status);
