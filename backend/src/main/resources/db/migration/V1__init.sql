-- Version 1 schema, PostgreSQL. Money is numeric(10,2) in INR.
create extension if not exists pg_trgm;

-- ===== Customers =====
create table app_user (
  id bigint generated always as identity primary key,
  name varchar(100) not null,
  email varchar(254) not null,
  phone varchar(15),
  password_hash varchar(100),
  google_sub varchar(64) unique,
  role varchar(10) not null default 'CUSTOMER' check (role in ('CUSTOMER','STAFF','OWNER')),
  email_verified boolean not null default false,
  terms_accepted_at timestamptz,
  marketing_opt_in_at timestamptz,
  created_at timestamptz not null default now()
);
create unique index ux_user_email on app_user (lower(email));
create table address (
  id bigint generated always as identity primary key,
  user_id bigint not null references app_user,
  recipient varchar(100) not null, phone varchar(15) not null,
  line1 varchar(200) not null, line2 varchar(200),
  city varchar(80) not null, state varchar(80) not null, pin_code char(6) not null,
  is_default boolean not null default false
);
create index on address(user_id);

-- ===== Catalog =====
create table category (
  id bigint generated always as identity primary key,
  parent_id bigint references category,
  name varchar(80) not null, handle varchar(100) not null unique
);
create table product (
  id bigint generated always as identity primary key,
  category_id bigint not null references category,
  title varchar(150) not null, handle varchar(180) not null unique,
  description varchar(5000) not null, brand varchar(80),
  country_of_origin varchar(60) not null,
  features jsonb not null default '[]', specifications jsonb not null default '{}',
  meta_title varchar(150), meta_description varchar(300),
  status varchar(10) not null default 'DRAFT' check (status in ('DRAFT','ACTIVE','ARCHIVED')),
  created_at timestamptz not null default now(), updated_at timestamptz not null default now()
);
create index on product(category_id) where status = 'ACTIVE';
create index ix_product_title_trgm on product using gin (title gin_trgm_ops);
create table handle_redirect (old_path varchar(220) primary key, new_path varchar(220) not null);
create table variant (
  id bigint generated always as identity primary key,
  product_id bigint not null references product,
  sku varchar(40) not null unique,
  gtin varchar(14), barcode varchar(40), mpn varchar(60),
  options jsonb not null default '{}',          -- {"color":"Red","size":"M"}
  mrp numeric(10,2) not null check (mrp > 0),
  price numeric(10,2) not null check (price > 0),
  cost_price numeric(10,2) check (cost_price >= 0),
  stock int not null default 0 check (stock >= 0),
  weight_grams int not null check (weight_grams > 0),
  length_cm numeric(6,1), width_cm numeric(6,1), height_cm numeric(6,1),
  hsn_code varchar(8),
  active boolean not null default true,
  check (price <= mrp)
);
create index on variant(product_id);
create table batch (
  id bigint generated always as identity primary key,
  variant_id bigint not null references variant,
  quantity int not null check (quantity >= 0), best_before date
);
create table product_image (
  id bigint generated always as identity primary key,
  product_id bigint not null references product, variant_id bigint references variant,
  url varchar(500) not null, alt_text varchar(200) not null, position int not null default 0
);
create index on product_image(product_id, position);
create table collection (
  id bigint generated always as identity primary key,
  name varchar(80) not null, handle varchar(100) not null unique, active boolean not null default true
);
create table collection_product (
  collection_id bigint references collection, product_id bigint references product,
  position int not null default 0, primary key (collection_id, product_id)
);
create table faq (
  id bigint generated always as identity primary key,
  product_id bigint references product,        -- null = store-wide
  question varchar(300) not null, answer varchar(2000) not null, position int not null default 0
);
create table price_history (
  id bigint generated always as identity primary key,
  variant_id bigint not null references variant,
  price numeric(10,2) not null, changed_at timestamptz not null default now()
);
create index on price_history(variant_id, changed_at desc);
create table stock_movement (
  id bigint generated always as identity primary key,
  variant_id bigint not null references variant,
  quantity int not null,
  reason varchar(10) not null check (reason in ('PURCHASE','SALE','RETURN','DAMAGE','ADJUST')),
  created_at timestamptz not null default now()
);

-- ===== Offers and cart =====
create table coupon (
  id bigint generated always as identity primary key,
  code varchar(30) not null unique,
  type varchar(7) not null check (type in ('PERCENT','FLAT')),
  value numeric(10,2) not null check (value > 0),
  min_order numeric(10,2) not null default 0, max_discount numeric(10,2),
  starts_at timestamptz not null, ends_at timestamptz not null,
  total_limit int, per_customer_limit int not null default 1,
  check (ends_at > starts_at), check (type <> 'PERCENT' or value <= 100)
);
create table cart (
  id bigint generated always as identity primary key,
  user_id bigint unique references app_user,
  guest_token uuid unique,
  updated_at timestamptz not null default now(),
  check (user_id is not null or guest_token is not null)
);
create table cart_item (
  cart_id bigint references cart on delete cascade, variant_id bigint references variant,
  quantity int not null check (quantity > 0), primary key (cart_id, variant_id)
);

-- ===== Orders =====
create table orders (
  id bigint generated always as identity primary key,
  order_no varchar(20) not null unique,
  user_id bigint references app_user,          -- null for guest orders
  contact_name varchar(100) not null, contact_email varchar(254) not null, contact_phone varchar(15) not null,
  delivery_type varchar(8) not null check (delivery_type in ('COURIER','PICKUP')),
  shipping_address jsonb,                      -- copy, so later edits don't change old orders
  status varchar(20) not null default 'PENDING_PAYMENT' check (status in
    ('PENDING_PAYMENT','PLACED','PACKED','SHIPPED','READY_FOR_PICKUP','DELIVERED','CANCELLED','RETURNED')),
  coupon_id bigint references coupon,
  subtotal numeric(10,2) not null, discount numeric(10,2) not null default 0,
  shipping_fee numeric(10,2) not null default 0, total numeric(10,2) not null,
  cod_amount numeric(10,2) not null default 0,
  pickup_code varchar(8),
  created_at timestamptz not null default now(),
  check (total = subtotal - discount + shipping_fee),
  check (cod_amount >= 0 and cod_amount < total),   -- partial COD: something is always prepaid
  check (delivery_type = 'PICKUP' or shipping_address is not null)
);
create index on orders(user_id, created_at desc);
create index on orders(status, created_at);
create table order_item (
  id bigint generated always as identity primary key,
  order_id bigint not null references orders,
  variant_id bigint not null references variant,
  title varchar(150) not null, sku varchar(40) not null,
  mrp numeric(10,2) not null, unit_price numeric(10,2) not null, unit_cost numeric(10,2),
  quantity int not null check (quantity > 0)
);
create index on order_item(order_id);
create index on order_item(variant_id);
create table payment (
  id bigint generated always as identity primary key,
  order_id bigint not null references orders,
  method varchar(6) not null check (method in ('ONLINE','COD')),
  gateway_order_id varchar(64), gateway_payment_id varchar(64) unique,
  amount numeric(10,2) not null check (amount > 0),
  status varchar(10) not null check (status in ('CREATED','PAID','FAILED')),
  created_at timestamptz not null default now()
);
create index on payment(order_id);
create table refund (
  id bigint generated always as identity primary key,
  payment_id bigint not null references payment,
  gateway_refund_id varchar(64) unique, amount numeric(10,2) not null check (amount > 0),
  status varchar(10) not null, created_at timestamptz not null default now()
);
create table shipment (
  id bigint generated always as identity primary key,
  order_id bigint not null references orders,
  courier varchar(60), tracking_no varchar(60), status varchar(20) not null,
  shipped_at timestamptz, delivered_at timestamptz
);
create table return_request (
  id bigint generated always as identity primary key,
  order_item_id bigint not null references order_item,
  quantity int not null check (quantity > 0),
  reason varchar(16) not null check (reason in ('DAMAGED','EXPIRED','NOT_AS_SHOWN','WRONG_ITEM')),
  evidence_urls jsonb not null default '[]',
  status varchar(10) not null default 'OPEN' check (status in ('OPEN','APPROVED','REJECTED','REFUNDED')),
  created_at timestamptz not null default now()
);
create table complaint (
  id bigint generated always as identity primary key,
  ticket_no varchar(20) not null unique, order_id bigint references orders,
  email varchar(254) not null, message varchar(2000) not null,
  created_at timestamptz not null default now(),
  acknowledged_at timestamptz, resolved_at timestamptz
);

-- ===== Records =====
create table product_daily_stats (
  product_id bigint references product, day date,
  views int not null default 0, cart_adds int not null default 0,
  primary key (product_id, day)
);
create table search_log (
  id bigint generated always as identity primary key,
  term varchar(100) not null, result_count int not null, created_at timestamptz not null default now()
);
create table audit_log (
  id bigint generated always as identity primary key,
  user_id bigint not null references app_user, action varchar(60) not null,
  entity varchar(40) not null, entity_id bigint, details jsonb,
  created_at timestamptz not null default now()
);
