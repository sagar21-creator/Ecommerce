# Automatic payment confirmation from bank alerts

When a customer pays your UPI ID, your bank sends you an SMS or email such as
"Rs.499.37 credited to A/c XX1234 ... UPI Ref 412345678901". The shop can read that message and confirm the
matching order by itself. It is optional. Without it you confirm payments by hand in Admin > Payments.

How it is matched: every waiting order asks for a slightly different amount (a few paise below the total). A credit
alert for exactly that amount confirms that order. If two orders match, the reference differs from the one the
customer typed, or the order was already cancelled, nothing is confirmed and the alert shows up in Admin > Payments
for you to check. The message text is not stored, only the amount and reference.

## Switch it on

1. Make a long random secret (for example `openssl rand -hex 32`) and set it as `ALERT_SECRET` in the server's `.env`. Restart the backend.
   Without `ALERT_SECRET` the address does not exist.
2. Send each credit alert to `POST https://YOUR-DOMAIN/api/hooks/bank-alert` with the header `X-Alert-Secret: <your secret>`
   and the message as the body (plain text, or JSON like `{"text": "..."}`).

## Ways to send the alert

- **Gmail (bank alert emails):** a small Google Apps Script on the mailbox that receives your bank's alerts. It runs every minute,
  finds unread mails from the bank's address, posts the text to the address above with `UrlFetchApp.fetch`, and marks them read.
- **SMS (Android phone with the bank SIM):** an SMS forwarder app that can call a web address for SMS from your bank's sender ID,
  sending the message text with the secret header.

Keep the secret private. Anyone who has it can confirm orders, so never put it in the website code or in chat.

## Limits

- Banks word their alerts differently. The reader looks for "credited/received", a rupee amount and a 12 digit reference.
  Test with a real Rs 1 payment, and check the result under "Bank alerts" in Admin > Payments.
- UPI alerts can be delayed. The order page keeps waiting, and orders with a customer reference are held for up to 48 hours.
- This is not a payment gateway. If money arrives after an order was cancelled, the alert is marked "paid after cancellation" and you refund by UPI.
