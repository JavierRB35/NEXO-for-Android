-- Prueba del servidor: psql -v ON_ERROR_STOP=1 -f schema.sql -f test.sql (crea antes los roles anon y authenticated).
\set ON_ERROR_STOP 1
begin;
set local role anon;
do $$
declare a text := repeat('a',64); b text := repeat('b',64); c text := repeat('c',64); d text := repeat('d',64);
  ra text := repeat('1',64); rb text := repeat('2',64); rc text := repeat('3',64);
  u uuid := gen_random_uuid(); r jsonb; code text; v bigint; bad text;
begin
  -- Vincular
  r := public.share_start(E' Uno\n', a, ra); assert (r->>'ok')::bool, r::text; code := r->>'code';
  assert code ~ '^[0-9]{6}$';
  assert public.share_join(code, 'X', a, ra)->>'error' = 'own';
  bad := lpad(((code::int + 1) % 1000000)::text, 6, '0');
  assert public.share_join(bad, 'Ana', b, rb)->>'error' = 'code';
  assert public.share_start('Ana', b, rb)->>'ok' = 'true'; -- ella también había abierto la pantalla
  r := public.share_join(code, 'Ana', b, rb); assert r->>'partner' = 'Uno', r::text;
  assert public.share_join(code, 'Eva', c, rc)->>'error' = 'code', 'el código se gasta';
  assert public.share_start('Uno', a, ra)->>'error' = 'linked';
  assert public.share_sync(a, 0)->>'partner' = 'Ana';
  -- Crear, leer, cambiar, conflicto
  r := public.share_push(a, u, 0, '{"title":"Cena"}', null); v := (r->>'rev')::bigint; assert v = 1, r::text;
  r := public.share_sync(b, 0); assert r->'items'->0->'payload'->>'title' = 'Cena' and r->'items'->0->>'mine' = 'false', r::text;
  assert (public.share_push(b, u, v, '{"title":"Cena 2"}', null)->>'rev')::bigint = 2;
  r := public.share_push(a, u, 1, '{"title":"Cena 3"}', null); assert r->>'error' = 'conflict' and r->'item'->'payload'->>'title' = 'Cena 2', r::text;
  assert jsonb_array_length(public.share_sync(a, 2)->'items') = 0;
  -- Un tercero no ve ni toca nada
  assert public.share_sync(c, 0)->>'error' = 'unknown';
  r := public.share_start('Eva', c, rc);
  assert jsonb_array_length(public.share_sync(c, 0)->'items') = 0;
  assert public.share_push(c, u, 2, '{"title":"robo"}', null)->>'rev' = '1';
  assert public.share_sync(b, 0)->'items'->0->'payload'->>'title' = 'Cena 2', 'otra pareja con el mismo uid no afecta';
  -- Solo quien la creó la quita
  assert public.share_push(b, u, 2, '{}', 'deleted')->>'error' = 'forbidden';
  assert public.share_push(a, u, 2, '{"title":"secreto"}', 'deleted')->>'ok' = 'true';
  r := public.share_sync(b, 2)->'items'->0; assert r->>'removed' = 'deleted' and r->'payload' = '{}', r::text;
  assert public.share_push(b, u, 3, '{"title":"vuelve"}', null)->>'error' = 'forbidden';
  assert public.share_push(a, u, 3, '{"title":"vuelve"}', null)->>'ok' = 'true';
  -- Móvil nuevo: el antiguo pierde el acceso
  assert public.share_recover(ra, d)->>'ok' = 'true';
  assert public.share_sync(a, 0)->>'error' = 'unknown';
  assert jsonb_array_length(public.share_sync(d, 0)->'items') = 1;
  assert public.share_recover(rb, d)->>'error' = 'linked';
  assert public.share_rename(d, 'Unoer')->>'ok' = 'true';
  assert public.share_sync(b, 0)->>'partner' = 'Unoer';
  -- Desvincular
  assert public.share_leave(b)->>'ok' = 'true';
  r := public.share_sync(d, 0); assert (r->>'ended')::bool and jsonb_array_length(r->'items') = 0;
  assert public.share_push(d, u, 0, '{}', null)->>'error' = 'ended';
  assert public.share_recover(ra, a)->>'error' = 'unknown';
  -- Entradas no válidas y límite de intentos
  assert public.share_start('', repeat('e',64), repeat('f',64))->>'error' = 'invalid';
  assert public.share_start('X', 'corto', repeat('f',64))->>'error' = 'invalid';
  assert public.share_start('X', null, null)->>'error' = 'invalid';
  assert public.share_push(c, gen_random_uuid(), 0, '[]', null)->>'error' = 'invalid';
  assert public.share_push(c, gen_random_uuid(), 0, '{}', 'otra')->>'error' = 'invalid';
  for i in 1..12 loop r := public.share_join('000000', 'Z', repeat('9',64), repeat('8',64)); end loop;
  assert r->>'error' = 'limit', r::text;
end $$;
-- Ninguna tabla es accesible directamente.
do $$ begin perform 1 from nexo.items; raise 'anon puede leer las tablas';
exception when insufficient_privilege then null; end $$;
do $$ begin perform nexo.hash('x'); raise 'anon puede usar funciones internas';
exception when insufficient_privilege then null; end $$;
rollback;
select 'servidor correcto' as resultado;
