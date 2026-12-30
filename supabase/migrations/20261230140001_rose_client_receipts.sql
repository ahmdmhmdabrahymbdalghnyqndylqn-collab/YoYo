create policy rose_own_error_receipts on public.yoyo_native_client_errors for select to authenticated using (user_id=(select auth.uid()));
create index if not exists rose_client_error_recent on public.yoyo_native_client_errors(user_id,stage,created_at desc);
create or replace function public.rose_limit_reports() returns trigger language plpgsql set search_path='' as $$
begin
 if exists(select 1 from public.yoyo_native_client_errors where user_id=new.user_id and stage=new.stage and created_at>now()-interval '10 minutes' and error=new.error) then return null; end if;
 new.created_at:=now();
 return new;
end $$;
create trigger rose_limit_client_reports before insert on public.yoyo_native_client_errors for each row execute function public.rose_limit_reports();
