-- One-time links sent by email: verify an address, or reset a password. Only a hash of the link is kept.
create table email_token (
  id bigint generated always as identity primary key,
  user_id bigint not null references app_user,
  purpose varchar(10) not null check (purpose in ('VERIFY','RESET')),
  token_hash varchar(64) not null unique,
  expires_at timestamptz not null,
  used_at timestamptz
);
create index on email_token(user_id, purpose);

alter table orders add column delivered_at timestamptz;

-- A return request is one row per order line; a customer's claim can create several rows.
alter table return_request
  add column order_id bigint references orders,
  add column note varchar(500),
  add column admin_note varchar(500),
  add column restock boolean not null default false,
  add column refund_amount numeric(10,2),
  add column resolved_at timestamptz;
create index on return_request(order_id);
create index on return_request(status, created_at);
