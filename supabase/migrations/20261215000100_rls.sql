-- GymApp · Row Level Security. Nunca incluir la service_role key en el APK: el cliente usa la anon key + estas políticas.

-- ===== Catálogo: lectura pública, escritura solo service_role =====
alter table public.muscle             enable row level security;
alter table public.equipment          enable row level security;
alter table public.evidence_rule      enable row level security;
alter table public.achievement        enable row level security;
alter table public.app_release        enable row level security;
alter table public.exercise           enable row level security;
alter table public.exercise_muscle    enable row level security;
alter table public.exercise_equipment enable row level security;

create policy "catálogo legible" on public.muscle        for select to anon, authenticated using (true);
create policy "catálogo legible" on public.equipment     for select to anon, authenticated using (true);
create policy "catálogo legible" on public.evidence_rule for select to anon, authenticated using (true);
create policy "catálogo legible" on public.achievement   for select to anon, authenticated using (true);
create policy "catálogo legible" on public.app_release   for select to anon, authenticated using (true);

-- Ejercicios: catálogo (owner_id null) + los propios del usuario
create policy "leer catálogo o propios" on public.exercise for select to anon, authenticated
  using (owner_id is null or owner_id = (select auth.uid()));
create policy "crear propios" on public.exercise for insert to authenticated
  with check (owner_id = (select auth.uid()));
create policy "editar propios" on public.exercise for update to authenticated
  using (owner_id = (select auth.uid())) with check (owner_id = (select auth.uid()));
create policy "borrar propios" on public.exercise for delete to authenticated
  using (owner_id = (select auth.uid()));

create policy "leer relaciones" on public.exercise_muscle for select to anon, authenticated
  using (exists (select 1 from public.exercise e where e.id = exercise_id
                 and (e.owner_id is null or e.owner_id = (select auth.uid()))));
create policy "gestionar relaciones propias" on public.exercise_muscle for all to authenticated
  using (exists (select 1 from public.exercise e where e.id = exercise_id and e.owner_id = (select auth.uid())))
  with check (exists (select 1 from public.exercise e where e.id = exercise_id and e.owner_id = (select auth.uid())));

create policy "leer relaciones" on public.exercise_equipment for select to anon, authenticated
  using (exists (select 1 from public.exercise e where e.id = exercise_id
                 and (e.owner_id is null or e.owner_id = (select auth.uid()))));
create policy "gestionar relaciones propias" on public.exercise_equipment for all to authenticated
  using (exists (select 1 from public.exercise e where e.id = exercise_id and e.owner_id = (select auth.uid())))
  with check (exists (select 1 from public.exercise e where e.id = exercise_id and e.owner_id = (select auth.uid())));

-- ===== Datos propios: cada usuario solo ve y modifica lo suyo =====
do $$
declare t text;
begin
  foreach t in array array['routine','routine_day','routine_exercise','workout','workout_set',
                           'personal_record','body_measurement','nutrition_log','user_achievement'] loop
    execute format('alter table public.%I enable row level security', t);
    execute format('create policy "solo propios" on public.%I for all to authenticated
                    using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()))', t);
  end loop;
end $$;

alter table public.profile enable row level security;
create policy "solo propio perfil" on public.profile for all to authenticated
  using (id = (select auth.uid())) with check (id = (select auth.uid()));

-- ===== Social =====
alter table public.squad        enable row level security;
alter table public.squad_member enable row level security;
alter table public.challenge    enable row level security;

create or replace function public.is_squad_member(sid uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select exists (select 1 from public.squad_member m where m.squad_id = sid and m.user_id = (select auth.uid()));
$$;

create policy "miembros leen escuadra" on public.squad for select to authenticated
  using (owner_id = (select auth.uid()) or public.is_squad_member(id));
create policy "crear escuadra" on public.squad for insert to authenticated
  with check (owner_id = (select auth.uid()));
create policy "dueño gestiona escuadra" on public.squad for update to authenticated
  using (owner_id = (select auth.uid()));
create policy "dueño borra escuadra" on public.squad for delete to authenticated
  using (owner_id = (select auth.uid()));

create policy "miembros ven miembros" on public.squad_member for select to authenticated
  using (public.is_squad_member(squad_id));
create policy "unirse uno mismo" on public.squad_member for insert to authenticated
  with check (user_id = (select auth.uid()));
create policy "salir uno mismo" on public.squad_member for delete to authenticated
  using (user_id = (select auth.uid()));

create policy "miembros ven retos" on public.challenge for select to authenticated
  using (public.is_squad_member(squad_id));
