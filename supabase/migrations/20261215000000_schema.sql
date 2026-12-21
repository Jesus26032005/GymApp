-- GymApp · Esquema inicial (Fase 0). Ver PLAN.md §6.
-- Convención de sincronización: id uuid generado en el cliente, user_id, updated_at, deleted_at (borrado lógico).

create extension if not exists pgcrypto;

-- ============ Utilidades ============
create or replace function public.set_updated_at() returns trigger
language plpgsql as $$
begin
  new.updated_at = now();
  return new;
end $$;

-- ============ Catálogo público ============
create table public.muscle (
  code        text primary key,               -- coincide con MuscleGroup.code (Kotlin)
  name_es     text not null,
  name_en     text not null,
  body_region text not null check (body_region in ('upper','lower','core')),
  is_major    boolean not null default false  -- sujeto a la regla FREQ_2X
);

create table public.equipment (
  code    text primary key,                   -- coincide con Equipment.code (Kotlin)
  name_es text not null
);

create table public.exercise (
  id                uuid primary key default gen_random_uuid(),
  name_es           text not null,
  name_en           text,
  description_es    text,
  movement_pattern  text not null default 'unclassified'
                    check (movement_pattern in ('squat','hinge','lunge','h_push','v_push','h_pull','v_pull','core','isolation','unclassified')),
  mechanic          text not null default 'compound' check (mechanic in ('compound','isolation')),
  level             text not null default 'beginner' check (level in ('beginner','intermediate','advanced')),
  contraindications text[] not null default '{}',   -- shoulder, elbow, wrist, lower_back, hip, knee, ankle
  -- Origen y licencia (atribución obligatoria CC-BY-SA para datos de wger)
  source            text not null default 'wger',
  wger_id           integer unique,
  license           text,
  license_author    text,
  review_status     text not null default 'pending' check (review_status in ('pending','reviewed')),
  owner_id          uuid references auth.users on delete cascade, -- null = catálogo; no null = ejercicio propio
  updated_at        timestamptz not null default now(),
  deleted_at        timestamptz
);
create index exercise_owner_idx on public.exercise (owner_id, updated_at);

create table public.exercise_muscle (
  exercise_id uuid not null references public.exercise on delete cascade,
  muscle_code text not null references public.muscle,
  role        text not null check (role in ('primary','secondary')), -- secondary = 0,5 serie (VOL_FRACTIONAL)
  primary key (exercise_id, muscle_code)
);

create table public.exercise_equipment (
  exercise_id    uuid not null references public.exercise on delete cascade,
  equipment_code text not null references public.equipment,
  primary key (exercise_id, equipment_code)
);

create table public.evidence_rule (
  code           text primary key,             -- coincide con EvidenceCatalog (Kotlin)
  statement_es   text not null,
  evidence_level text not null check (evidence_level in ('high','moderate','low')),
  citation       text not null,
  url            text
);

-- ============ Datos del usuario ============
create table public.profile (
  id                uuid primary key references auth.users on delete cascade,
  display_name      text,
  birth_year        smallint,
  experience        text check (experience in ('none','beginner','intermediate','advanced')),
  goal              text check (goal in ('health','hypertrophy','strength','fat_loss','power')),
  days_per_week     smallint check (days_per_week between 2 and 6),
  session_minutes   smallint,
  equipment_codes   text[] not null default '{}',
  injuries          text[] not null default '{}',
  unit_system       text not null default 'metric' check (unit_system in ('metric','imperial')),
  parq_completed_at timestamptz,
  parq_flagged      boolean not null default false, -- PAR-Q+ positivo: mostrar aviso médico
  updated_at        timestamptz not null default now()
);

create table public.routine (
  id               uuid primary key,
  user_id          uuid not null references auth.users on delete cascade,
  name             text not null,
  origin           text not null check (origin in ('generated','template','manual')),
  generator_params jsonb,
  active           boolean not null default false,
  updated_at       timestamptz not null default now(),
  deleted_at       timestamptz
);

create table public.routine_day (
  id         uuid primary key,
  routine_id uuid not null references public.routine on delete cascade,
  user_id    uuid not null references auth.users on delete cascade,
  position   smallint not null,
  name       text not null,
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create table public.routine_exercise (
  id             uuid primary key,
  routine_day_id uuid not null references public.routine_day on delete cascade,
  user_id        uuid not null references auth.users on delete cascade,
  exercise_id    uuid not null references public.exercise,
  position       smallint not null,
  sets           smallint not null check (sets > 0),
  rep_min        smallint not null,
  rep_max        smallint not null,
  target_rir     smallint check (target_rir between 0 and 5),
  rest_seconds   smallint,
  superset_group smallint,
  rule_codes     text[] not null default '{}',   -- reglas de evidencia que justifican la prescripción
  updated_at     timestamptz not null default now(),
  deleted_at     timestamptz,
  check (rep_min <= rep_max)
);

create table public.workout (
  id              uuid primary key,
  user_id         uuid not null references auth.users on delete cascade,
  routine_day_id  uuid references public.routine_day on delete set null,
  source          text not null default 'live' check (source in ('live','manual')), -- manual = anotado después (comprobante nivel 0)
  started_at      timestamptz not null,
  ended_at        timestamptz,
  readiness_score smallint check (readiness_score between 0 and 100),
  notes           text,
  updated_at      timestamptz not null default now(),
  deleted_at      timestamptz
);

create table public.workout_set (
  id           uuid primary key,
  workout_id   uuid not null references public.workout on delete cascade,
  user_id      uuid not null references auth.users on delete cascade,
  exercise_id  uuid not null references public.exercise,
  position     smallint not null,
  set_type     text not null default 'working' check (set_type in ('warmup','working','drop','failure')),
  weight_kg    numeric(6,2),
  reps         smallint,
  rir          smallint,
  rpe          numeric(3,1),
  completed_at timestamptz,
  updated_at   timestamptz not null default now(),
  deleted_at   timestamptz
);
create index workout_set_exercise_idx on public.workout_set (user_id, exercise_id, completed_at);

create table public.personal_record (
  id             uuid primary key,
  user_id        uuid not null references auth.users on delete cascade,
  exercise_id    uuid not null references public.exercise,
  kind           text not null check (kind in ('e1rm','max_weight','max_reps','max_volume')),
  value          numeric not null,
  workout_set_id uuid references public.workout_set on delete set null,
  achieved_at    timestamptz not null,
  updated_at     timestamptz not null default now(),
  deleted_at     timestamptz
);

create table public.body_measurement (
  id           uuid primary key,
  user_id      uuid not null references auth.users on delete cascade,
  measured_on  date not null,
  weight_kg    numeric(5,2),
  body_fat_pct numeric(4,1),
  waist_cm     numeric(5,1),
  extra        jsonb,
  updated_at   timestamptz not null default now(),
  deleted_at   timestamptz
);

create table public.nutrition_log (
  id         uuid primary key,
  user_id    uuid not null references auth.users on delete cascade,
  logged_on  date not null,
  protein_g  numeric(6,1),
  kcal       integer,
  source     text check (source in ('manual','barcode')),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

-- ============ Grupos de entrenamiento (PLAN.md §4.1) ============
create table public.training_group (
  id                 uuid primary key default gen_random_uuid(),
  name               text not null check (char_length(name) between 1 and 60),
  kind               text not null check (kind in ('friends','gym','coach')),
  description        text check (char_length(description) <= 500),
  owner_id           uuid not null references auth.users on delete cascade,
  invite_code        text unique not null default encode(gen_random_bytes(6), 'hex'),
  max_members        smallint not null default 20 check (max_members between 2 and 100),
  auto_share_default boolean not null default false,
  created_at         timestamptz not null default now(),
  updated_at         timestamptz not null default now()
);

create table public.group_member (
  group_id   uuid not null references public.training_group on delete cascade,
  user_id    uuid not null references auth.users on delete cascade,
  role       text not null default 'member' check (role in ('owner','admin','coach','member')),
  status     text not null default 'active' check (status in ('active','banned')),
  auto_share boolean not null default false,   -- compartir automáticamente mis entrenos en este grupo
  joined_at  timestamptz not null default now(),
  primary key (group_id, user_id)
);
create index group_member_user_idx on public.group_member (user_id);

create table public.group_routine (             -- rutinas publicadas por coach/admin para copiar
  group_id   uuid not null references public.training_group on delete cascade,
  routine_id uuid not null references public.routine on delete cascade,
  shared_by  uuid not null references auth.users on delete cascade,
  shared_at  timestamptz not null default now(),
  primary key (group_id, routine_id)
);

-- ============ Comprobantes de entreno (PLAN.md §4.2) ============
create table public.workout_proof (
  id              uuid primary key,
  workout_id      uuid not null references public.workout on delete cascade,
  user_id         uuid not null references auth.users on delete cascade,
  kind            text not null check (kind in ('session','sensor','photo','video','location')),
  level           smallint not null default 0 check (level between 0 and 4), -- lo calcula compute_proof_level(), nunca el cliente
  storage_path    text,                       -- bucket 'proofs': '{user_id}/{workout_id}/{id}.webp|mp4'
  thumb_path      text,
  sha256          text unique check (sha256 ~ '^[0-9a-f]{64}$'), -- un mismo archivo no puede reutilizarse
  captured_at     timestamptz,                -- hora del dispositivo (informativa)
  received_at     timestamptz not null default now(), -- hora del servidor (la que cuenta)
  metadata        jsonb not null default '{}', -- hr_avg, hr_max, ai_reps, ai_reps_match, at_gym
  file_expires_at timestamptz,                -- retención: video 7 días, foto 30 días
  updated_at      timestamptz not null default now(),
  deleted_at      timestamptz
);
create index workout_proof_workout_idx on public.workout_proof (workout_id);
create index workout_proof_expiry_idx on public.workout_proof (file_expires_at) where storage_path is not null;

create table public.workout_share (              -- un entreno publicado en un grupo
  workout_id     uuid not null references public.workout on delete cascade,
  group_id       uuid not null references public.training_group on delete cascade,
  user_id        uuid not null references auth.users on delete cascade,
  summary        jsonb not null default '{}',   -- duración, ejercicios, series, volumen, récords (lo que ve el grupo)
  proof_level    smallint not null default 0,   -- máximo nivel de sus comprobantes (lo mantiene un trigger)
  coach_approved boolean not null default false,
  shared_at      timestamptz not null default now(),
  primary key (workout_id, group_id)
);
create index workout_share_group_idx on public.workout_share (group_id, shared_at desc);

create table public.proof_review (               -- aprobación por coach/admin
  id          uuid primary key default gen_random_uuid(),
  proof_id    uuid not null references public.workout_proof on delete cascade,
  reviewer_id uuid not null references auth.users on delete cascade,
  decision    text not null check (decision in ('approved','rejected')),
  comment     text check (char_length(comment) <= 280),
  created_at  timestamptz not null default now(),
  unique (proof_id, reviewer_id)
);

create table public.share_reaction (
  workout_id uuid not null,
  group_id   uuid not null,
  user_id    uuid not null references auth.users on delete cascade,
  emoji      text not null check (emoji in ('💪','🔥','👏','🏆')),
  created_at timestamptz not null default now(),
  primary key (workout_id, group_id, user_id),
  foreign key (workout_id, group_id) references public.workout_share on delete cascade
);

create table public.share_comment (
  id         uuid primary key default gen_random_uuid(),
  workout_id uuid not null,
  group_id   uuid not null,
  user_id    uuid not null references auth.users on delete cascade,
  body       text not null check (char_length(body) between 1 and 280),
  created_at timestamptz not null default now(),
  deleted_at timestamptz,
  foreign key (workout_id, group_id) references public.workout_share on delete cascade
);
create index share_comment_share_idx on public.share_comment (workout_id, group_id, created_at);

create table public.challenge (
  id              uuid primary key default gen_random_uuid(),
  group_id        uuid not null references public.training_group on delete cascade,
  title           text not null check (char_length(title) between 1 and 80),
  metric          text not null check (metric in ('sessions','who_minutes','streak','volume_pct')),
  target          numeric not null check (target > 0),
  min_proof_level smallint not null default 1 check (min_proof_level between 0 and 4),
  created_by      uuid not null references auth.users on delete cascade,
  starts_on       date not null,
  ends_on         date not null,
  check (starts_on <= ends_on)
);

create table public.content_report (
  id          uuid primary key default gen_random_uuid(),
  reporter_id uuid not null references auth.users on delete cascade,
  group_id    uuid references public.training_group on delete cascade,
  target_type text not null check (target_type in ('share','comment','proof','user')),
  target_id   uuid not null,
  reason      text not null check (char_length(reason) between 1 and 500),
  status      text not null default 'open' check (status in ('open','resolved')),
  created_at  timestamptz not null default now()
);

create table public.user_block (
  blocker_id uuid not null references auth.users on delete cascade,
  blocked_id uuid not null references auth.users on delete cascade,
  created_at timestamptz not null default now(),
  primary key (blocker_id, blocked_id),
  check (blocker_id <> blocked_id)
);
-- La ubicación del gimnasio NO se guarda en el servidor: el check-in se calcula en el móvil
-- y solo llega metadata.at_gym = true/false en un comprobante de tipo 'location'.

-- ============ Logros ============
create table public.achievement (
  code           text primary key,
  name_es        text not null,
  description_es text not null
);

create table public.user_achievement (
  user_id     uuid not null references auth.users on delete cascade,
  code        text not null references public.achievement,
  unlocked_at timestamptz not null default now(),
  primary key (user_id, code)
);

-- ============ Distribución propia ============
create table public.app_release (
  version_code       integer primary key,
  version_name       text not null,
  min_supported_code integer not null,  -- versiones por debajo deben actualizar
  apk_url            text not null,     -- GitHub Releases
  sha256             text not null check (sha256 ~ '^[0-9a-f]{64}$'),
  changelog_es       text,
  published_at       timestamptz not null default now()
);

-- ============ Triggers updated_at + índices de sincronización ============
do $$
declare t text;
begin
  foreach t in array array['exercise','profile','routine','routine_day','routine_exercise','workout',
                           'workout_set','personal_record','body_measurement','nutrition_log',
                           'training_group','workout_proof'] loop
    execute format('create trigger %I_updated_at before update on public.%I
                    for each row execute function public.set_updated_at()', t, t);
  end loop;
  foreach t in array array['routine','routine_day','routine_exercise','workout','workout_set',
                           'personal_record','body_measurement','nutrition_log','workout_proof'] loop
    execute format('create index %I_sync_idx on public.%I (user_id, updated_at)', t, t);
  end loop;
end $$;

-- ============ Perfil automático al registrarse ============
create or replace function public.handle_new_user() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  insert into public.profile (id) values (new.id) on conflict do nothing;
  return new;
end $$;

create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function public.handle_new_user();

-- ============ Grupos: el creador entra como dueño ============
create or replace function public.add_group_owner() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  insert into public.group_member (group_id, user_id, role, auto_share)
  values (new.id, new.owner_id, 'owner', new.auto_share_default)
  on conflict (group_id, user_id) do update set role = 'owner', status = 'active';
  return new;
end $$;

create trigger training_group_add_owner
  after insert on public.training_group
  for each row execute function public.add_group_owner();

-- ============ Comprobantes: el nivel lo calcula el servidor (PLAN.md §4.2) ============
-- Niveles: 0 Anotado · 1 Registrado · 2 Con sensor · 3 Con foto/video · 4 Reps verificadas.
-- Disuasión, no garantía: lo que se origina en el móvil puede falsearse; la aprobación humana es la señal más fuerte.
create or replace function public.compute_proof_level() returns trigger
language plpgsql security definer set search_path = '' as $$
declare
  w          public.workout%rowtype;
  win_end    timestamptz;
  file_ok    boolean;
begin
  select * into w from public.workout where id = new.workout_id and deleted_at is null;
  if w.id is null or w.user_id <> new.user_id then
    raise exception 'El entreno no existe o no pertenece al usuario';
  end if;
  if new.storage_path is not null and split_part(new.storage_path, '/', 1) <> new.user_id::text then
    raise exception 'Ruta de archivo no válida';
  end if;

  new.received_at := now();                           -- nunca se acepta la hora del cliente
  win_end := coalesce(w.ended_at, now()) + interval '30 minutes';

  if w.source <> 'live' then
    new.level := 0;                                   -- Anotado
  elsif new.kind in ('session', 'location') then
    new.level := case
      when w.ended_at is not null and w.ended_at - w.started_at >= interval '15 minutes' then 1
      else 0 end;
  elsif new.kind = 'sensor' then
    -- Frecuencia cardiaca leída de Health Connect durante la sesión
    new.level := case when coalesce((new.metadata ->> 'hr_max')::int, 0) >= 100 then 2 else 0 end;
  else -- 'photo' | 'video'
    file_ok := new.storage_path is not null and new.sha256 is not null
               and exists (select 1 from storage.objects o
                           where o.bucket_id = 'proofs' and o.name = new.storage_path);
    new.level := case
      when not file_ok then 0
      when new.captured_at is null or new.captured_at not between w.started_at and win_end then 0
      -- tolerancia offline: puede subirse hasta 48 h después de la sesión
      when new.received_at > win_end + interval '48 hours' then 0
      when new.kind = 'video' and coalesce((new.metadata ->> 'ai_reps_match')::boolean, false) then 4
      else 3 end;
  end if;

  new.file_expires_at := case new.kind
    when 'video' then now() + interval '7 days'
    when 'photo' then now() + interval '30 days'
    else null end;
  return new;
end $$;

create trigger workout_proof_compute_level
  before insert on public.workout_proof
  for each row execute function public.compute_proof_level();

-- Mantener workout_share.proof_level = máximo nivel vigente de los comprobantes del entreno
create or replace function public.refresh_share_proof_level() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  update public.workout_share s
     set proof_level = coalesce((select max(p.level) from public.workout_proof p
                                  where p.workout_id = s.workout_id and p.deleted_at is null), 0)
   where s.workout_id = coalesce(new.workout_id, old.workout_id);
  return null;
end $$;

create trigger workout_proof_refresh_share
  after insert or update or delete on public.workout_proof
  for each row execute function public.refresh_share_proof_level();

-- Al compartir: validar propiedad y calcular campos que el cliente no controla
create or replace function public.init_workout_share() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  if not exists (select 1 from public.workout w
                 where w.id = new.workout_id and w.user_id = new.user_id and w.deleted_at is null) then
    raise exception 'Solo puedes compartir tus propios entrenos';
  end if;
  new.proof_level := coalesce((select max(p.level) from public.workout_proof p
                                where p.workout_id = new.workout_id and p.deleted_at is null), 0);
  new.coach_approved := false;
  new.shared_at := now();
  return new;
end $$;

create trigger workout_share_init
  before insert on public.workout_share
  for each row execute function public.init_workout_share();

-- Aprobación de coach/admin: marca el entreno como aprobado en los grupos donde el revisor es staff
create or replace function public.apply_proof_review() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  update public.workout_share s
     set coach_approved = (new.decision = 'approved')
    from public.workout_proof p
   where p.id = new.proof_id
     and s.workout_id = p.workout_id
     and exists (select 1 from public.group_member m
                  where m.group_id = s.group_id and m.user_id = new.reviewer_id
                    and m.status = 'active' and m.role in ('owner','admin','coach'));
  return new;
end $$;

create trigger proof_review_apply
  after insert on public.proof_review
  for each row execute function public.apply_proof_review();
