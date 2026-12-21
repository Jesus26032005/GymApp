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

-- ===== Grupos: funciones auxiliares (security definer evita recursión en las políticas) =====
create or replace function public.group_role(gid uuid) returns text
language sql stable security definer set search_path = '' as $$
  select m.role from public.group_member m
   where m.group_id = gid and m.user_id = (select auth.uid()) and m.status = 'active';
$$;

create or replace function public.is_group_member(gid uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select public.group_role(gid) is not null;
$$;

create or replace function public.is_group_admin(gid uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select coalesce(public.group_role(gid) in ('owner','admin'), false);
$$;

create or replace function public.is_group_staff(gid uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select coalesce(public.group_role(gid) in ('owner','admin','coach'), false);
$$;

-- Coach: rol 'coach', o dueño de un grupo de tipo coach. Es quien ve el detalle de las series.
create or replace function public.is_group_coach(gid uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select coalesce(public.group_role(gid) = 'coach'
         or (public.group_role(gid) = 'owner'
             and exists (select 1 from public.training_group g where g.id = gid and g.kind = 'coach')), false);
$$;

-- ¿Bloqueé a este usuario?
create or replace function public.is_blocked(other uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select exists (select 1 from public.user_block b
                  where b.blocker_id = (select auth.uid()) and b.blocked_id = other);
$$;

-- ===== Grupos: tablas =====
alter table public.training_group enable row level security;
alter table public.group_member   enable row level security;
alter table public.group_routine  enable row level security;
alter table public.challenge      enable row level security;
alter table public.content_report enable row level security;
alter table public.user_block     enable row level security;

-- owner_id también: el INSERT ... RETURNING se evalúa antes de que el trigger añada al dueño como miembro
create policy "miembros ven el grupo" on public.training_group for select to authenticated
  using (owner_id = (select auth.uid()) or public.is_group_member(id));
create policy "crear grupo propio" on public.training_group for insert to authenticated
  with check (owner_id = (select auth.uid()));
create policy "admins editan el grupo" on public.training_group for update to authenticated
  using (public.is_group_admin(id)) with check (public.is_group_admin(id));
create policy "dueño borra el grupo" on public.training_group for delete to authenticated
  using (owner_id = (select auth.uid()));

-- Unirse solo con join_group(); cambiar roles solo con set_member_role() / ban_member()
revoke insert, update on public.group_member from anon, authenticated;
grant update (auto_share) on public.group_member to authenticated;

create policy "miembros ven miembros" on public.group_member for select to authenticated
  using (public.is_group_member(group_id));
create policy "cambiar mi auto_share" on public.group_member for update to authenticated
  using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));
create policy "salir o expulsar" on public.group_member for delete to authenticated
  using (role <> 'owner' and (user_id = (select auth.uid()) or public.is_group_admin(group_id)));

create policy "miembros ven rutinas del grupo" on public.group_routine for select to authenticated
  using (public.is_group_member(group_id));
create policy "staff publica rutinas propias" on public.group_routine for insert to authenticated
  with check (public.is_group_staff(group_id) and shared_by = (select auth.uid())
              and exists (select 1 from public.routine r where r.id = routine_id and r.user_id = (select auth.uid())));
create policy "retirar rutina" on public.group_routine for delete to authenticated
  using (shared_by = (select auth.uid()) or public.is_group_admin(group_id));

-- Los miembros pueden leer (para copiar) las rutinas publicadas en sus grupos
create policy "leer rutina compartida" on public.routine for select to authenticated
  using (exists (select 1 from public.group_routine gr
                  where gr.routine_id = routine.id and public.is_group_member(gr.group_id)));
create policy "leer días de rutina compartida" on public.routine_day for select to authenticated
  using (exists (select 1 from public.group_routine gr
                  where gr.routine_id = routine_day.routine_id and public.is_group_member(gr.group_id)));
create policy "leer ejercicios de rutina compartida" on public.routine_exercise for select to authenticated
  using (exists (select 1 from public.routine_day d
                   join public.group_routine gr on gr.routine_id = d.routine_id
                  where d.id = routine_exercise.routine_day_id and public.is_group_member(gr.group_id)));

create policy "miembros ven retos" on public.challenge for select to authenticated
  using (public.is_group_member(group_id));
create policy "staff crea retos" on public.challenge for insert to authenticated
  with check (public.is_group_staff(group_id) and created_by = (select auth.uid()));
create policy "staff edita retos" on public.challenge for update to authenticated
  using (public.is_group_staff(group_id)) with check (public.is_group_staff(group_id));
create policy "staff borra retos" on public.challenge for delete to authenticated
  using (public.is_group_staff(group_id));

create policy "reportar" on public.content_report for insert to authenticated
  with check (reporter_id = (select auth.uid())
              and (group_id is null or public.is_group_member(group_id)));
create policy "ver mis reportes o los de mi grupo (admin)" on public.content_report for select to authenticated
  using (reporter_id = (select auth.uid()) or (group_id is not null and public.is_group_admin(group_id)));
create policy "admin resuelve reportes" on public.content_report for update to authenticated
  using (group_id is not null and public.is_group_admin(group_id))
  with check (group_id is not null and public.is_group_admin(group_id));

create policy "mis bloqueos" on public.user_block for all to authenticated
  using (blocker_id = (select auth.uid())) with check (blocker_id = (select auth.uid()));

-- ===== Comprobantes y feed =====
alter table public.workout_proof  enable row level security;
alter table public.workout_share  enable row level security;
alter table public.proof_review   enable row level security;
alter table public.share_reaction enable row level security;
alter table public.share_comment  enable row level security;

-- Los comprobantes son inmutables: solo se puede marcar deleted_at
revoke update on public.workout_proof from anon, authenticated;
grant update (deleted_at) on public.workout_proof to authenticated;

create policy "ver comprobantes propios o compartidos conmigo" on public.workout_proof for select to authenticated
  using (user_id = (select auth.uid())
         or (not public.is_blocked(user_id)
             and exists (select 1 from public.workout_share s
                          where s.workout_id = workout_proof.workout_id and public.is_group_member(s.group_id))));
create policy "crear comprobante propio" on public.workout_proof for insert to authenticated
  with check (user_id = (select auth.uid()));
create policy "retirar comprobante propio" on public.workout_proof for update to authenticated
  using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));
create policy "borrar comprobante propio" on public.workout_proof for delete to authenticated
  using (user_id = (select auth.uid()));

-- workout_share no se edita: se borra y se vuelve a compartir (proof_level y coach_approved los mantienen triggers)
revoke update on public.workout_share from anon, authenticated;

create policy "ver feed de mis grupos" on public.workout_share for select to authenticated
  using (user_id = (select auth.uid())
         or (public.is_group_member(group_id) and not public.is_blocked(user_id)));
create policy "compartir en mis grupos" on public.workout_share for insert to authenticated
  with check (user_id = (select auth.uid()) and public.is_group_member(group_id));
create policy "dejar de compartir o moderar" on public.workout_share for delete to authenticated
  using (user_id = (select auth.uid()) or public.is_group_admin(group_id));

-- El coach ve el detalle del entreno compartido (series, pesos); el resto del grupo solo ve workout_share.summary
create policy "coach ve entrenos compartidos" on public.workout for select to authenticated
  using (exists (select 1 from public.workout_share s
                  where s.workout_id = workout.id and public.is_group_coach(s.group_id)));
create policy "coach ve series compartidas" on public.workout_set for select to authenticated
  using (exists (select 1 from public.workout_share s
                  where s.workout_id = workout_set.workout_id and public.is_group_coach(s.group_id)));

create policy "ver revisiones de mis comprobantes o de mis grupos" on public.proof_review for select to authenticated
  using (reviewer_id = (select auth.uid())
         or exists (select 1 from public.workout_proof p where p.id = proof_id and p.user_id = (select auth.uid()))
         or exists (select 1 from public.workout_proof p
                      join public.workout_share s on s.workout_id = p.workout_id
                     where p.id = proof_id and public.is_group_staff(s.group_id)));
create policy "staff revisa comprobantes ajenos" on public.proof_review for insert to authenticated
  with check (reviewer_id = (select auth.uid())
              and exists (select 1 from public.workout_proof p
                            join public.workout_share s on s.workout_id = p.workout_id
                           where p.id = proof_id
                             and p.user_id <> (select auth.uid())       -- nadie se aprueba a sí mismo
                             and public.is_group_staff(s.group_id)));

create policy "ver reacciones" on public.share_reaction for select to authenticated
  using (public.is_group_member(group_id));
create policy "reaccionar" on public.share_reaction for insert to authenticated
  with check (user_id = (select auth.uid()) and public.is_group_member(group_id));
create policy "cambiar mi reacción" on public.share_reaction for update to authenticated
  using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));
create policy "quitar mi reacción" on public.share_reaction for delete to authenticated
  using (user_id = (select auth.uid()));

revoke update on public.share_comment from anon, authenticated;
grant update (deleted_at) on public.share_comment to authenticated;

create policy "ver comentarios" on public.share_comment for select to authenticated
  using (public.is_group_member(group_id) and not public.is_blocked(user_id));
create policy "comentar" on public.share_comment for insert to authenticated
  with check (user_id = (select auth.uid()) and public.is_group_member(group_id));
create policy "retirar comentario (autor o admin)" on public.share_comment for update to authenticated
  using (user_id = (select auth.uid()) or public.is_group_admin(group_id))
  with check (user_id = (select auth.uid()) or public.is_group_admin(group_id));

-- ===== Funciones RPC de grupos =====
create or replace function public.join_group(p_invite_code text) returns uuid
language plpgsql security definer set search_path = '' as $$
declare
  uid uuid := (select auth.uid());
  g   public.training_group%rowtype;
  n   int;
begin
  if uid is null then raise exception 'Debes iniciar sesión'; end if;
  select * into g from public.training_group where invite_code = lower(trim(p_invite_code));
  if g.id is null then raise exception 'Código de invitación no válido'; end if;
  if exists (select 1 from public.group_member m where m.group_id = g.id and m.user_id = uid) then
    if exists (select 1 from public.group_member m
                where m.group_id = g.id and m.user_id = uid and m.status = 'banned') then
      raise exception 'No puedes unirte a este grupo';
    end if;
    return g.id;
  end if;
  select count(*) into n from public.group_member m where m.group_id = g.id and m.status = 'active';
  if n >= g.max_members then raise exception 'El grupo está completo'; end if;
  insert into public.group_member (group_id, user_id, role, auto_share)
  values (g.id, uid, 'member', g.auto_share_default);
  return g.id;
end $$;

-- Solo el dueño nombra admins; dueño y admins asignan coach/miembro. Nunca se toca al dueño.
create or replace function public.set_member_role(p_group uuid, p_user uuid, p_role text) returns void
language plpgsql security definer set search_path = '' as $$
declare
  my_role     text := public.group_role(p_group);
  target_role text;
begin
  if p_role not in ('admin','coach','member') then raise exception 'Rol no válido'; end if;
  select m.role into target_role from public.group_member m
   where m.group_id = p_group and m.user_id = p_user and m.status = 'active';
  if target_role is null then raise exception 'El usuario no es miembro activo'; end if;
  if target_role = 'owner' then raise exception 'No se puede cambiar el rol del dueño'; end if;
  if my_role = 'owner' or (my_role = 'admin' and p_role <> 'admin' and target_role <> 'admin') then
    update public.group_member set role = p_role where group_id = p_group and user_id = p_user;
  else
    raise exception 'No tienes permiso para cambiar roles';
  end if;
end $$;

create or replace function public.ban_member(p_group uuid, p_user uuid) returns void
language plpgsql security definer set search_path = '' as $$
begin
  if not public.is_group_admin(p_group) then raise exception 'No tienes permiso'; end if;
  update public.group_member set status = 'banned'
   where group_id = p_group and user_id = p_user and role <> 'owner';
  delete from public.workout_share where group_id = p_group and user_id = p_user;
end $$;

-- Nombres visibles de los miembros, sin exponer el resto del perfil (edad, lesiones, PAR-Q…)
create or replace function public.group_member_profiles(p_group uuid)
returns table (user_id uuid, display_name text, role text)
language sql stable security definer set search_path = '' as $$
  select m.user_id, p.display_name, m.role
    from public.group_member m
    left join public.profile p on p.id = m.user_id
   where m.group_id = p_group and m.status = 'active' and public.is_group_member(p_group);
$$;

revoke execute on function public.join_group(text), public.set_member_role(uuid, uuid, text),
  public.ban_member(uuid, uuid), public.group_member_profiles(uuid) from public, anon;
grant execute on function public.join_group(text), public.set_member_role(uuid, uuid, text),
  public.ban_member(uuid, uuid), public.group_member_profiles(uuid) to authenticated;

-- ===== Storage: bucket privado de comprobantes =====
-- Ruta: '{user_id}/{workout_id}/{proof_id}.webp|mp4'. Lectura con URLs firmadas de corta duración.
-- La limpieza de archivos caducados (file_expires_at) la hará la Edge Function proof-cleanup (Fase 2),
-- usando la API de Storage: borrar filas de storage.objects con SQL no elimina el archivo.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('proofs', 'proofs', false, 8388608, array['image/webp', 'image/jpeg', 'video/mp4'])
on conflict (id) do update set public = false, file_size_limit = excluded.file_size_limit,
  allowed_mime_types = excluded.allowed_mime_types;

create policy "subir a mi carpeta de comprobantes" on storage.objects for insert to authenticated
  with check (bucket_id = 'proofs' and (storage.foldername(name))[1] = (select auth.uid())::text);
create policy "ver comprobantes propios o compartidos conmigo" on storage.objects for select to authenticated
  using (bucket_id = 'proofs' and (
          (storage.foldername(objects.name))[1] = (select auth.uid())::text
          or exists (select 1 from public.workout_proof p
                       join public.workout_share s on s.workout_id = p.workout_id
                      where (p.storage_path = objects.name or p.thumb_path = objects.name)
                        and p.deleted_at is null
                        and public.is_group_member(s.group_id))));
create policy "borrar mis comprobantes" on storage.objects for delete to authenticated
  using (bucket_id = 'proofs' and (storage.foldername(name))[1] = (select auth.uid())::text);
