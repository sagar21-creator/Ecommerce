-- Home page banners, edited in the admin panel
create table banner (
  id bigint generated always as identity primary key,
  eyebrow varchar(60),
  title varchar(80) not null,
  note varchar(140),
  cta varchar(30) not null default 'Shop now',
  href varchar(200) not null default '/',
  image varchar(300),
  sort_order int not null default 0,
  active boolean not null default true,
  created_at timestamptz not null default now()
);
create index on banner(active, sort_order);
