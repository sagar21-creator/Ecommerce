-- Lets a repeated "place order" request (double tap, retry) return the same order instead of creating a second one
alter table orders add column idempotency_key varchar(64);
create unique index ux_orders_idempotency on orders(idempotency_key) where idempotency_key is not null;
