-- Customer reviews. Only people who received the product can write one, and the owner approves it before it shows.
create table review (
  id bigint generated always as identity primary key,
  product_id bigint not null references product,
  user_id bigint not null references app_user,
  author_name varchar(60) not null,
  rating smallint not null check (rating between 1 and 5),
  title varchar(100),
  body varchar(1500) not null,
  status varchar(10) not null default 'PENDING' check (status in ('PENDING','APPROVED','REJECTED')),
  created_at timestamptz not null default now(),
  decided_at timestamptz,
  unique (product_id, user_id)
);
create index ix_review_product on review (product_id, created_at desc) where status = 'APPROVED';
create index ix_review_pending on review (status, created_at);
