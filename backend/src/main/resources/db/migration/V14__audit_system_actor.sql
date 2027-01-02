-- R-16: automatic actions (a bank alert or statement confirming a payment) have no signed-in person
alter table audit_log alter column user_id drop not null;
alter table audit_log add column actor varchar(40);
