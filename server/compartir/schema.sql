-- Servidor de «Compartir agenda» (Supabase, plan gratuito).
-- Las tablas viven en un esquema que la API no publica y nadie tiene permisos sobre ellas:
-- la única entrada son las funciones share_*, que identifican a cada Nexo por su secreto.
-- El secreto son 256 bits aleatorios creados en el móvil; aquí solo se guarda su huella.

create schema if not exists nexo;
revoke all on schema nexo from public, anon, authenticated;

create table nexo.links (
  id uuid primary key default gen_random_uuid(),
  rev bigint not null default 0,
  created_at timestamptz not null default now(),
  ended_at timestamptz
);
create table nexo.members (
  id uuid primary key default gen_random_uuid(),
  link_id uuid not null references nexo.links(id) on delete cascade,
  name text not null,
  secret_hash bytea not null unique,
  recovery_hash bytea not null unique,
  seen_at timestamptz not null default now()
);
create index members_link on nexo.members(link_id);
create table nexo.codes (
  code text primary key,
  member_id uuid not null unique references nexo.members(id) on delete cascade,
  expires_at timestamptz not null
);
create table nexo.items (
  link_id uuid not null references nexo.links(id) on delete cascade,
  uid uuid not null,
  author uuid not null references nexo.members(id) on delete cascade,
  changed_by uuid not null,
  rev bigint not null,
  payload jsonb not null,
  removed text,
  updated_at timestamptz not null default now(),
  primary key (link_id, uid)
);
create index items_rev on nexo.items(link_id, rev);
create index items_author on nexo.items(author);
create table nexo.attempts (
  kind text not null,
  origin bytea not null,
  at timestamptz not null default now()
);
create index attempts_at on nexo.attempts(kind, at);

alter table nexo.links enable row level security;
alter table nexo.members enable row level security;
alter table nexo.codes enable row level security;
alter table nexo.items enable row level security;
alter table nexo.attempts enable row level security;
revoke all on all tables in schema nexo from public, anon, authenticated;

create function nexo.hash(p text) returns bytea language sql immutable set search_path = '' as
$$ select pg_catalog.sha256(convert_to(p, 'UTF8')) $$;

create function nexo.origin() returns bytea language sql stable set search_path = '' as $$
  select nexo.hash(coalesce(
    nullif(current_setting('request.headers', true), '')::json ->> 'cf-connecting-ip',
    split_part(nullif(current_setting('request.headers', true), '')::json ->> 'x-forwarded-for', ',', 1),
    'local'))
$$;

create function nexo.clean_name(p text) returns text language sql immutable set search_path = '' as
$$ select left(btrim(regexp_replace(coalesce(p, ''), '[[:cntrl:]]+', ' ', 'g')), 40) $$;

create function nexo.valid_secret(p text) returns boolean language sql immutable set search_path = '' as
$$ select coalesce(p ~ '^[0-9a-f]{64}$', false) $$;

-- Crea la identidad de este Nexo y le da un código de seis cifras durante diez minutos.
create function public.share_start(p_name text, p_secret text, p_recovery text)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare v_member nexo.members; v_link uuid; v_code text; v_name text := nexo.clean_name(p_name);
begin
  if v_name = '' or not nexo.valid_secret(p_secret) or not nexo.valid_secret(p_recovery) then
    return jsonb_build_object('ok', false, 'error', 'invalid');
  end if;
  delete from nexo.attempts where at < now() - interval '1 day';
  if (select count(*) from nexo.attempts where kind = 'start' and origin = nexo.origin()
        and at > now() - interval '1 hour') >= 30
     or (select count(*) from nexo.attempts where kind = 'start' and at > now() - interval '1 hour') >= 500 then
    return jsonb_build_object('ok', false, 'error', 'limit');
  end if;
  insert into nexo.attempts(kind, origin) values ('start', nexo.origin());
  delete from nexo.links l where (l.ended_at < now() - interval '60 days')
    or (l.created_at < now() - interval '1 day' and (select count(*) from nexo.members m where m.link_id = l.id) < 2);

  select * into v_member from nexo.members where secret_hash = nexo.hash(p_secret);
  if found then
    if (select count(*) from nexo.members where link_id = v_member.link_id) > 1 then
      return jsonb_build_object('ok', false, 'error', 'linked');
    end if;
    update nexo.members set name = v_name where id = v_member.id;
  else
    insert into nexo.links default values returning id into v_link;
    insert into nexo.members(link_id, name, secret_hash, recovery_hash)
      values (v_link, v_name, nexo.hash(p_secret), nexo.hash(p_recovery)) returning * into v_member;
  end if;

  delete from nexo.codes where member_id = v_member.id or expires_at < now();
  for i in 1..20 loop
    -- gen_random_uuid es criptográficamente aleatorio; random() no lo es.
    v_code := lpad((('x' || substr(replace(gen_random_uuid()::text, '-', ''), 1, 8))::bit(32)::bigint % 1000000)::text, 6, '0');
    insert into nexo.codes values (v_code, v_member.id, now() + interval '10 minutes') on conflict do nothing;
    if found then
      return jsonb_build_object('ok', true, 'member', v_member.id, 'link', v_member.link_id,
        'code', v_code, 'seconds', 600);
    end if;
  end loop;
  return jsonb_build_object('ok', false, 'error', 'limit');
end $$;

-- Une este Nexo al que mostró el código. El código se gasta.
create function public.share_join(p_code text, p_name text, p_secret text, p_recovery text)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare v_owner nexo.members; v_mine nexo.members; v_new uuid; v_name text := nexo.clean_name(p_name);
begin
  if v_name = '' or not nexo.valid_secret(p_secret) or not nexo.valid_secret(p_recovery) then
    return jsonb_build_object('ok', false, 'error', 'invalid');
  end if;
  if (select count(*) from nexo.attempts where kind = 'join' and origin = nexo.origin()
        and at > now() - interval '15 minutes') >= 10
     or (select count(*) from nexo.attempts where kind = 'join' and at > now() - interval '10 minutes') >= 300 then
    return jsonb_build_object('ok', false, 'error', 'limit');
  end if;
  insert into nexo.attempts(kind, origin) values ('join', nexo.origin());

  select * into v_mine from nexo.members where secret_hash = nexo.hash(p_secret);
  if found and (select count(*) from nexo.members where link_id = v_mine.link_id) > 1 then
    return jsonb_build_object('ok', false, 'error', 'linked');
  end if;
  if exists (select 1 from nexo.codes where code = p_code and member_id = v_mine.id) then
    return jsonb_build_object('ok', false, 'error', 'own');
  end if;

  delete from nexo.codes c using nexo.members m
    where c.code = p_code and c.expires_at > now() and m.id = c.member_id returning m.* into v_owner;
  if not found then return jsonb_build_object('ok', false, 'error', 'code'); end if;

  if v_mine.id is not null then delete from nexo.links where id = v_mine.link_id; end if;
  insert into nexo.members(link_id, name, secret_hash, recovery_hash)
    values (v_owner.link_id, v_name, nexo.hash(p_secret), nexo.hash(p_recovery)) returning id into v_new;
  return jsonb_build_object('ok', true, 'member', v_new, 'link', v_owner.link_id, 'partner', v_owner.name);
end $$;

-- Lo que ha cambiado desde p_since en el vínculo de este Nexo.
create function public.share_sync(p_secret text, p_since bigint)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare v_me nexo.members; v_partner text; v_items jsonb; v_ended boolean;
begin
  select * into v_me from nexo.members where secret_hash = nexo.hash(p_secret);
  if not found then return jsonb_build_object('ok', false, 'error', 'unknown'); end if;
  if v_me.seen_at < now() - interval '1 hour' then
    update nexo.members set seen_at = now() where id = v_me.id;
  end if;
  select ended_at is not null into v_ended from nexo.links where id = v_me.link_id;
  select name into v_partner from nexo.members where link_id = v_me.link_id and id <> v_me.id limit 1;
  select coalesce(jsonb_agg(x.o order by x.rev), '[]') into v_items from (
    select i.rev, jsonb_build_object('uid', i.uid, 'rev', i.rev, 'mine', i.author = v_me.id,
      'byMe', i.changed_by = v_me.id, 'removed', i.removed, 'payload', i.payload) o
    from nexo.items i where i.link_id = v_me.link_id and i.rev > coalesce(p_since, 0)
    order by i.rev limit 200) x;
  return jsonb_build_object('ok', true, 'member', v_me.id, 'link', v_me.link_id, 'name', v_me.name,
    'partner', v_partner, 'ended', v_ended, 'items', v_items, 'more', jsonb_array_length(v_items) = 200);
end $$;

-- Guarda una cita si nadie la ha cambiado desde p_base; si no, devuelve la versión actual.
create function public.share_push(p_secret text, p_uid uuid, p_base bigint, p_payload jsonb, p_removed text)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare v_me nexo.members; v_item nexo.items; v_exists boolean; v_rev bigint;
begin
  select * into v_me from nexo.members where secret_hash = nexo.hash(p_secret);
  if not found then return jsonb_build_object('ok', false, 'error', 'unknown'); end if;
  if p_uid is null or p_payload is null or jsonb_typeof(p_payload) <> 'object'
     or octet_length(p_payload::text) > 100000 or p_removed not in ('deleted', 'stopped') then
    return jsonb_build_object('ok', false, 'error', 'invalid');
  end if;
  -- Bloquear el vínculo ordena los cambios: nadie puede ver una revisión antes que otra anterior.
  perform 1 from nexo.links where id = v_me.link_id and ended_at is null for update;
  if not found then return jsonb_build_object('ok', false, 'error', 'ended'); end if;

  select * into v_item from nexo.items where link_id = v_me.link_id and uid = p_uid;
  v_exists := found;
  if v_exists and v_item.rev <> coalesce(p_base, 0) then
    return jsonb_build_object('ok', false, 'error', 'conflict', 'item', jsonb_build_object('uid', v_item.uid,
      'rev', v_item.rev, 'mine', v_item.author = v_me.id, 'byMe', v_item.changed_by = v_me.id,
      'removed', v_item.removed, 'payload', v_item.payload));
  end if;
  if not v_exists and p_removed is not null then return jsonb_build_object('ok', true, 'rev', 0); end if;
  -- Solo quien la compartió puede quitarla o volver a ponerla para los dos.
  if v_exists and v_item.author <> v_me.id and (p_removed is not null or v_item.removed is not null) then
    return jsonb_build_object('ok', false, 'error', 'forbidden');
  end if;
  if not v_exists and (select count(*) from nexo.items where link_id = v_me.link_id) >= 5000 then
    return jsonb_build_object('ok', false, 'error', 'limit');
  end if;

  update nexo.links set rev = rev + 1 where id = v_me.link_id returning rev into v_rev;
  insert into nexo.items(link_id, uid, author, changed_by, rev, payload, removed)
    values (v_me.link_id, p_uid, v_me.id, v_me.id, v_rev,
      case when p_removed is null then p_payload else '{}'::jsonb end, p_removed)
  on conflict (link_id, uid) do update set changed_by = excluded.changed_by, rev = excluded.rev,
    payload = excluded.payload, removed = excluded.removed, updated_at = now();
  return jsonb_build_object('ok', true, 'rev', v_rev);
end $$;

create function public.share_rename(p_secret text, p_name text)
returns jsonb language plpgsql security definer set search_path = '' as $$
begin
  if nexo.clean_name(p_name) = '' then return jsonb_build_object('ok', false, 'error', 'invalid'); end if;
  update nexo.members set name = nexo.clean_name(p_name) where secret_hash = nexo.hash(p_secret);
  return jsonb_build_object('ok', found, 'error', case when found then null else 'unknown' end);
end $$;

-- Rompe el vínculo y borra del servidor todo lo compartido. Cada móvil conserva sus citas.
create function public.share_leave(p_secret text)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare v_me nexo.members;
begin
  select * into v_me from nexo.members where secret_hash = nexo.hash(p_secret);
  if not found then return jsonb_build_object('ok', true); end if;
  update nexo.links set ended_at = coalesce(ended_at, now()) where id = v_me.link_id;
  delete from nexo.items where link_id = v_me.link_id;
  if (select count(*) from nexo.members where link_id = v_me.link_id) < 2 then
    delete from nexo.links where id = v_me.link_id;
  end if;
  return jsonb_build_object('ok', true);
end $$;

-- Móvil nuevo con la copia restaurada: sustituye al anterior, que deja de tener acceso.
create function public.share_recover(p_recovery text, p_secret text)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare v_me nexo.members;
begin
  if not nexo.valid_secret(p_recovery) or not nexo.valid_secret(p_secret) then
    return jsonb_build_object('ok', false, 'error', 'invalid');
  end if;
  select m.* into v_me from nexo.members m join nexo.links l on l.id = m.link_id and l.ended_at is null
    where m.recovery_hash = nexo.hash(p_recovery);
  if not found then return jsonb_build_object('ok', false, 'error', 'unknown'); end if;
  if exists (select 1 from nexo.members where secret_hash = nexo.hash(p_secret) and id <> v_me.id) then
    return jsonb_build_object('ok', false, 'error', 'linked');
  end if;
  update nexo.members set secret_hash = nexo.hash(p_secret) where id = v_me.id;
  return jsonb_build_object('ok', true, 'member', v_me.id, 'link', v_me.link_id, 'name', v_me.name);
end $$;

revoke all on all functions in schema nexo from public, anon, authenticated;
revoke all on function public.share_start(text, text, text), public.share_join(text, text, text, text),
  public.share_sync(text, bigint), public.share_push(text, uuid, bigint, jsonb, text),
  public.share_rename(text, text), public.share_leave(text), public.share_recover(text, text)
  from public, authenticated;
grant execute on function public.share_start(text, text, text), public.share_join(text, text, text, text),
  public.share_sync(text, bigint), public.share_push(text, uuid, bigint, jsonb, text),
  public.share_rename(text, text), public.share_leave(text), public.share_recover(text, text) to anon;
