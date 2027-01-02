-- R-10: remember what the first request with an idempotency key asked for, so a reused key with a different checkout is refused
alter table orders add column idem_fingerprint varchar(64);
