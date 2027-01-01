create table trials(app text, device text, started timestamptz default now(), primary key(app, device));
alter table trials enable row level security;
create function trial_start(p_app text, p_device text) returns bigint
language sql security definer set search_path = public as $$
  insert into trials(app, device) values(p_app, p_device) on conflict do nothing;
  select (extract(epoch from started) * 1000)::bigint from trials where app = p_app and device = p_device;
$$;
