-- R-13: refunds for approved returns go through the same "refunds to send" list as cancellations.
-- An order can have several returns, so the one-line-per-order rule now applies only to cancellation lines.
alter table refund_due drop constraint refund_due_order_id_key;
alter table refund_due add column return_request_id bigint references return_request;
create unique index refund_due_order_uq on refund_due(order_id) where return_request_id is null;
create unique index refund_due_return_uq on refund_due(return_request_id) where return_request_id is not null;
alter table refund_due drop constraint refund_due_kind_check;
alter table refund_due add constraint refund_due_kind_check check (kind in ('REFUND','CHECK','RETURN'));
