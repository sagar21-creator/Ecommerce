-- R-05: only an alert that confirmed a payment blocks the same reference. An alert that failed or found no order
-- can be sent again (for example after the order is created or the problem is fixed).
drop index if exists bank_alert_utr_uq;
create unique index bank_alert_utr_confirmed_uq on bank_alert(utr) where utr is not null and outcome = 'CONFIRMED';
