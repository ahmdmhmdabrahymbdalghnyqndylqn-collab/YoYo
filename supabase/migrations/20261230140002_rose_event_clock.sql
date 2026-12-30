create or replace function public.rose_event_clock() returns trigger language plpgsql set search_path='' as $$
begin
 new.created_at:=now();
 new.expires_at:=case when new.kind='chat' then null when new.kind='story' then now()+interval '24 hours' else now()+interval '170 seconds' end;
 return new;
end $$;
create trigger rose_set_event_clock before insert on public.yoyo_native_events for each row execute function public.rose_event_clock();
