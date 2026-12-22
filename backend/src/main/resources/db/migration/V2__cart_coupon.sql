alter table cart add column coupon_code varchar(30);
create index ix_cart_guest_updated on cart(updated_at) where user_id is null;
