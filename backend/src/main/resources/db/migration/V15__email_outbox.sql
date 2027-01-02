-- R-17: emails are saved first and sent by a job that retries, so a mail server outage does not lose them.
-- The text is removed once the mail is sent or given up on, because some mails carry one-time links.
create table email_outbox (
  id bigint generated always as identity primary key,
  to_addr varchar(254) not null, subject varchar(300) not null, text_body text, html_body text,
  status varchar(8) not null default 'PENDING' check (status in ('PENDING','SENT','FAILED')),
  attempts int not null default 0, last_error varchar(300),
  created_at timestamptz not null default now(), next_attempt_at timestamptz not null default now(), sent_at timestamptz
);
create index email_outbox_due on email_outbox(next_attempt_at) where status = 'PENDING';
