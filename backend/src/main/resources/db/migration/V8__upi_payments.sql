-- Payments by UPI QR: the customer pays to the shop's UPI ID, then the payment is confirmed
-- by the owner, by a bank statement upload, or by a forwarded bank credit alert.
alter table payment drop constraint if exists payment_status_check;
alter table payment add constraint payment_status_check check (status in ('CREATED','SUBMITTED','PAID','FAILED'));
alter table payment
  add column upi_amount numeric(10,2),        -- the exact amount to pay (a few paise less than the order, so it is unique)
  add column utr varchar(12),                 -- bank reference the customer typed in, or the one from the bank alert
  add column submitted_at timestamptz,
  add column confirmed_at timestamptz,
  add column confirmed_via varchar(10);       -- MANUAL, STATEMENT or ALERT
create unique index payment_utr_uq on payment(utr) where utr is not null;
create unique index payment_open_upi_amount_uq on payment(upi_amount)
  where upi_amount is not null and status in ('CREATED','SUBMITTED');

-- every bank credit alert that reaches the shop, and what was done with it (no message text is kept)
create table bank_alert (
  id bigint generated always as identity primary key,
  received_at timestamptz not null default now(),
  amount numeric(10,2), utr varchar(12), order_no varchar(20),
  outcome varchar(16) not null
);
create unique index bank_alert_utr_uq on bank_alert(utr) where utr is not null;
