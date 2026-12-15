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

-- ============ Social (Fase 3) ============
create table public.squad (
  id          uuid primary key default gen_random_uuid(),
  name        text not null,
  owner_id    uuid not null references auth.users on delete cascade,
  invite_code text unique not null default encode(gen_random_bytes(6), 'hex'),
  created_at  timestamptz not null default now()
);

create table public.squad_member (
  squad_id  uuid not null references public.squad on delete cascade,
  user_id   uuid not null references auth.users on delete cascade,
  joined_at timestamptz not null default now(),
  primary key (squad_id, user_id)
);

create table public.challenge (
  id        uuid primary key default gen_random_uuid(),
  squad_id  uuid not null references public.squad on delete cascade,
  metric    text not null check (metric in ('sessions','volume','streak')),
  starts_on date not null,
  ends_on   date not null,
  check (starts_on <= ends_on)
);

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
                           'workout_set','personal_record','body_measurement','nutrition_log'] loop
    execute format('create trigger %I_updated_at before update on public.%I
                    for each row execute function public.set_updated_at()', t, t);
  end loop;
  foreach t in array array['routine','routine_day','routine_exercise','workout','workout_set',
                           'personal_record','body_measurement','nutrition_log'] loop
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
