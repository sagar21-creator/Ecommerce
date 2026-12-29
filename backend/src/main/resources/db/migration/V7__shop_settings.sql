-- Settings the owner can change from the admin panel. A missing key means "use application.yml".
create table shop_setting (
  key varchar(40) primary key,
  value varchar(500) not null,
  updated_at timestamptz not null default now()
);
