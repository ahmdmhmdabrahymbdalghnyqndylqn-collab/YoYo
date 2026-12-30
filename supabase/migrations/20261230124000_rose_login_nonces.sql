create table public.rose_login_nonces (
 nonce uuid primary key, used_at timestamptz not null default now()
);
alter table public.rose_login_nonces enable row level security;
revoke all on public.rose_login_nonces from anon, authenticated, public;
grant select,insert,delete on public.rose_login_nonces to service_role;
