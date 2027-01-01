-- Customer cancellation and refunds owed. Refunds are sent by hand by UPI, so each one is a line the owner ticks off.
alter table orders add column cancelled_at timestamptz, add column cancelled_by varchar(8);   -- CUSTOMER or SHOP
create table refund_due (
  id bigint generated always as identity primary key,
  order_id bigint not null unique references orders,
  amount numeric(10,2) not null check (amount > 0),     -- what goes back to the customer
  fee numeric(10,2) not null default 0 check (fee >= 0), -- cancellation charge kept by the shop
  status varchar(8) not null default 'PENDING' check (status in ('PENDING','DONE')),
  reference varchar(40), created_at timestamptz not null default now(), done_at timestamptz
);
create index on refund_due(status, created_at);
