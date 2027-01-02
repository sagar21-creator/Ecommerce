-- R-11: an order cancelled or expired while the customer had sent a payment reference leaves a line for the owner to
-- look at the bank, and refund if the money did arrive. kind tells the two apart.
alter table refund_due add column kind varchar(8) not null default 'REFUND' check (kind in ('REFUND','CHECK'));
