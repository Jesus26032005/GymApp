# GymApp — Plan completo de elaboración

> Versión 2 · Fecha: 2026-12-14
> Plataforma: Android (Kotlin) · Backend: **Supabase** · Publicación: **distribución propia**
> Restricción: **costo $0 en desarrollo**
> Principio rector: **cada recomendación de entrenamiento se respalda en una fuente médica o científica certificada** (ACSM, OMS, NSCA, meta-análisis revisados por pares).

---

## Índice
1. [Investigación de mercado](#1-investigación-de-mercado)
2. [Base científica del entrenamiento](#2-base-científica-del-entrenamiento)
3. [Motor de rutinas automáticas](#3-motor-de-rutinas-automáticas-basado-en-evidencia)
4. [Catálogo de características por fase](#4-catálogo-de-características-por-fase)
5. [Arquitectura técnica](#5-arquitectura-técnica)
6. [Base de datos en Supabase](#6-base-de-datos-en-supabase)
7. [Distribución propia](#7-distribución-propia)
8. [Stack 100 % gratuito y riesgos de coste](#8-stack-100--gratuito-y-riesgos-de-coste)
9. [Seguridad, privacidad y aspectos legales](#9-seguridad-privacidad-y-aspectos-legales)
10. [Calidad y pruebas](#10-calidad-y-pruebas)
11. [Hoja de ruta detallada](#11-hoja-de-ruta-detallada)
12. [Métricas de éxito](#12-métricas-de-éxito)
13. [Fuentes](#13-fuentes)

---

## 1. Investigación de mercado

### 1.1 Tamaño y tendencias
- Las estimaciones para 2026 van de **7.7 a 13.9 mil millones USD**, con un crecimiento de ~13 % anual (Grand View Research, Future Market Insights, Fortune Business Insights). Las consultoras discrepan bastante.
- **Motores de crecimiento:**
  - Personalización con IA y planes adaptativos.
  - Integración con wearables (~65 % de las apps).
  - Gamificación y retos sociales (~45 %).
  - Bienestar mental (~35 %).
- **El gran problema sin resolver es la retención.** eMarketer señala que las apps de salud ya son mainstream, pero les cuesta mantener a los usuarios. Las funciones de IA solo retienen si son *accionables*.

### 1.2 Mapa competitivo

| App | Fortaleza | Debilidad / hueco |
|---|---|---|
| **Strong** | UI minimalista; su app de reloj es la más elogiada | Solo 3 rutinas gratis; sin red social; sin web |
| **Hevy** | Red social; plan gratuito amplio | Gratis: 4 rutinas, 7 ejercicios propios, 3 meses de historial; Wear OS "barebones" |
| **Fitbod** | Planes con IA; mapa de recuperación muscular | **Sin Android**; sin plan gratuito (muro de pago tras 3 entrenos); sin red social |
| **Jefit** | Biblioteca enorme; comunidad grande | UI saturada; anuncios |
| **MacroFactor Workouts** | Programación y análisis sofisticados | De pago; curva de aprendizaje |
| **Boostcamp** | Programas de coaches reconocidos | Menor personalización automática |
| **Alpha Progression / Gravl** | Progresión automática / IA | De pago para lo avanzado |

### 1.3 Quejas de usuarios = oportunidades

| # | Queja | Evidencia | Respuesta de GymApp |
|---|---|---|---|
| 1 | **Paywalls y cobros** | Queja nº 1 en 9 de 20 apps analizadas | Núcleo **gratis y sin límites artificiales** |
| 2 | **Datos imprecisos o perdidos** | ~28 % de las reseñas negativas (fuente comercial) | **Offline-first** + sincronización robusta con Supabase |
| 3 | **Registro lento** | "Logging is still too slow" se repite | Serie en **1 toque**, por voz, autocompletado |
| 4 | **Android relegado** | Fitbod sin Android; Hevy flojo en Wear OS | **Android-first** |
| 5 | **Entreno aislado de la nutrición y el sueño** | Las apps detectan el estancamiento, pero no la causa | Cruce entreno + sueño + proteína |
| 6 | **Sin corrección de técnica** | Petición frecuente | Pose detection en el dispositivo |
| 7 | **Recomendaciones sin fundamento** | Rutinas genéricas o "de influencer" | **"Ciencia transparente"**: cada sugerencia cita su fuente |
| 8 | **Batería** | El tracking en segundo plano la agota | Sin servicios persistentes innecesarios |

### 1.4 Características que el mercado considera estándar (sin ellas no compites)
Registro de series, peso y repeticiones · temporizador de descanso · biblioteca de ejercicios con instrucciones · rutinas y plantillas · historial y gráficas · récords personales · calculadora de discos y de 1RM · medidas corporales · tema oscuro · exportación de datos.

### 1.5 Características que diferencian (las tienen pocas apps, o solo de pago)
Rutinas autogeneradas · progresión automática · recuperación muscular · wearables · IA conversacional · corrección de técnica · retos sociales · integración con nutrición.

---

## 2. Base científica del entrenamiento

> Toda regla del motor de rutinas sale de esta tabla. En la app, cada sugerencia muestra un botón **"¿Por qué?"** que enseña la fuente. Ese es nuestro diferenciador "Ciencia transparente".

### 2.1 Fuentes de referencia (jerarquía de evidencia)
1. **ACSM Position Stand 2026**: *Resistance Training Prescription for Muscle Function, Hypertrophy, and Physical Performance in Healthy Adults: An Overview of Reviews* (Medicine & Science in Sports & Exercise). Es la primera gran actualización desde 2009 y se basa en 137 revisiones sistemáticas.
2. **OMS: Directrices sobre actividad física y comportamiento sedentario (2020)**. Recomendación fuerte, con certeza moderada.
3. **NSCA: *Essentials of Strength Training and Conditioning*** (manual de referencia para la certificación CSCS).
4. **Meta-análisis revisados por pares**:
   - Schoenfeld et al. 2017 (volumen e hipertrofia).
   - Schoenfeld et al. 2017 (volumen y fuerza).
   - Pelland et al. 2024/2026 (volumen y frecuencia, "series fraccionales").
   - Singer et al. 2024 (descanso entre series).
5. **PAR-Q+** (cuestionario de aptitud para la actividad física, validado internacionalmente) para el cribado de seguridad.

### 2.2 Reglas de prescripción

| Variable | Recomendación | Fuente | Nivel de evidencia |
|---|---|---|---|
| **Mínimo para la salud** | Fuerza ≥ 2 días/semana con los grandes grupos musculares | OMS 2020; ACSM 2026 | Alto |
| **Cardio para la salud** | 150–300 min/semana moderado, o 75–150 min vigoroso | OMS 2020 | Alto |
| **Mayores de 65** | Añadir equilibrio y fuerza funcional ≥ 3 días/semana | OMS 2020 | Alto |
| **Frecuencia por músculo** | Cada grupo mayor **≥ 2 veces/semana** | ACSM 2026 | Alto |
| **Volumen (hipertrofia)** | Empezar con ~10 series/músculo/semana; la respuesta crece con el volumen (dosis-respuesta) | ACSM 2026; Schoenfeld 2017 | Alto |
| **Volumen (avanzado)** | 12–20 series/músculo/semana. Rendimientos decrecientes por encima; sin beneficio detectable más allá de ~30 series fraccionales | Revisión de "hard sets"; Pelland 2024 | Moderado |
| **Conteo de series** | Indirectas = 0.5 (p. ej., el press de banca suma 0.5 al tríceps) | Pelland 2024 | Moderado |
| **Carga para fuerza** | ≥ ~80 % 1RM, 2–3 series por ejercicio, 1–6 repeticiones | ACSM 2026; NSCA | Alto |
| **Carga para hipertrofia** | Hipertrofia similar en un rango amplio de cargas (~30–85 % 1RM) si se trabaja cerca del fallo. Por defecto, 6–15 repeticiones | ACSM 2026; Schoenfeld 2017 | Alto |
| **Potencia** | 30–70 % 1RM, con el levantamiento a máxima velocidad | ACSM 2026 | Moderado-alto |
| **Proximidad al fallo** | El fallo **no es necesario** para el adulto promedio. Usar RIR 1–3 (compuestos 2–3, aislamiento 0–2) | ACSM 2026 | Moderado |
| **Descanso** | > 60 s da un pequeño beneficio; no hay diferencia clara > 90 s. Por defecto: compuestos 2–3 min, aislamiento 60–90 s | Singer 2024; NSCA | Moderado |
| **Máquinas vs. peso libre** | Sin diferencia consistente para el adulto promedio, así que se elige por equipo y preferencia | ACSM 2026 | Moderado |
| **Periodización compleja** | No mejora de forma consistente los resultados del adulto promedio. **Priorizar la constancia sobre la complejidad** | ACSM 2026 | Moderado |
| **Progresión de carga** | Aumentar ~2–10 % cuando se completa el rango de repeticiones (doble progresión) | ACSM 2009; NSCA | Moderado |
| **Descarga (deload)** | Cada 4–8 semanas o ante estancamiento/fatiga | Consenso práctico | **Bajo**: marcarlo como "práctica común" |
| **Principiantes** | "Lo más importante es pasar de nada a algo." Programas simples, cuerpo completo | ACSM 2026 | Alto |

> **Política de evidencia en la app:** cada regla lleva una etiqueta (Alto / Moderado / Bajo). Si la evidencia es baja, la app lo dice. Nunca presentamos una opinión como ciencia.

### 2.3 Seguridad
- **PAR-Q+ obligatorio en el onboarding.** Si alguna respuesta es positiva, se muestra un aviso para consultar a un profesional de la salud antes de empezar, y se generan rutinas de intensidad baja.
- Aviso legal claro: la app **no sustituye el consejo médico**.
- Modo lesión: el usuario marca una zona (hombro, rodilla, lumbar) y el motor excluye o sustituye los ejercicios que la cargan.

---

## 3. Motor de rutinas automáticas (basado en evidencia)

### 3.1 Entrada (cuestionario de unos 45 s)
| Pregunta | Opciones |
|---|---|
| Objetivo | Salud general · Hipertrofia · Fuerza · Pérdida de grasa · Potencia/deporte |
| Experiencia | Nunca entrené · < 6 meses · 6 meses–2 años · > 2 años |
| Días por semana | 2 · 3 · 4 · 5 · 6 |
| Minutos por sesión | 30 · 45 · 60 · 75 · 90 |
| Equipamiento | Gym completo · Home gym · Mancuernas · Bandas · Peso corporal |
| Lesiones / exclusiones | Zonas y ejercicios concretos |
| Edad | Activa las reglas para > 65 (OMS) |
| Preferencias | Ejercicios favoritos o vetados; máquinas vs. peso libre |

### 3.2 Algoritmo (motor de reglas local, offline y gratis)
1. **Elegir la división** para garantizar una frecuencia ≥ 2 por músculo (ACSM):

   | Días | División |
   |---|---|
   | 2 | Full Body A/B |
   | 3 | Full Body A/B/C |
   | 4 | Upper/Lower × 2 |
   | 5 | Upper/Lower + Push/Pull/Legs |
   | 6 | Push/Pull/Legs × 2 |

2. **Fijar el volumen semanal objetivo por músculo** según la experiencia:
   - Principiante: 8–10 series.
   - Intermedio: 10–14.
   - Avanzado: 14–20.

   Se cuentan las series fraccionales (Pelland).
3. **Seleccionar los ejercicios** cubriendo los patrones de movimiento: sentadilla, bisagra de cadera, empuje horizontal y vertical, tirón horizontal y vertical, zancada y core. Los compuestos van primero y los de aislamiento después. Se filtra por equipo y lesiones.
4. **Asignar repeticiones, carga y RIR** según el objetivo (tabla 2.2).
5. **Ajustar al tiempo disponible**: duración ≈ Σ(series × (tiempo de trabajo + descanso)). Si se pasa del tiempo, se reducen primero los ejercicios de aislamiento o se usan superseries antagonistas.
6. **Calcular el peso inicial**: en la semana 1 la app sugiere una carga conservadora (RIR 3–4) y la calibra con lo que el usuario registra.
7. **Validar**: se comprueba que cada músculo cumple su frecuencia y su volumen mínimos y que ninguno supera el techo. Se genera un **informe "¿Por qué esta rutina?"** con las citas.

### 3.3 Adaptación continua
- **Doble progresión**: si se completa el tope del rango de repeticiones con el RIR objetivo, se sube la carga un 2–5 % en tren superior y un 5–10 % en tren inferior.
- **Detección de estancamiento**: 3 sesiones sin progreso en el 1RM estimado → se sugiere un cambio de variante o una descarga.
- **Readiness** (Fase 2): un sueño o una HRV bajos según Health Connect reducen el volumen del día un 20–30 %.
- **Regeneración** cada 4–8 semanas o cuando cambian los días, el equipo o el objetivo.
- **Rutinas siempre editables.** El usuario manda, pero la app le avisa si un cambio rompe una regla de evidencia (p. ej., "Pecho solo 1 vez por semana").

### 3.4 También disponible
- **Plantillas clásicas** (Full Body para principiante, Upper/Lower, PPL, 5/3/1), revisadas contra las reglas de la sección 2.
- **Creación manual** ilimitada.

---

## 4. Catálogo de características por fase

### 🟢 Fase 1: MVP (estándar de mercado + motor de rutinas)
| # | Característica |
|---|---|
| 1 | Onboarding con **PAR-Q+** y cuestionario de objetivos |
| 2 | **Generador automático de rutinas** basado en evidencia + plantillas + creación manual |
| 3 | Registro ultrarrápido: 1 toque, autocompletado con la última sesión, RIR/RPE, calentamiento, superseries, drop sets |
| 4 | Temporizador de descanso automático según el tipo de ejercicio (notificación y vibración) |
| 5 | Biblioteca de ejercicios (~800+, datos abiertos de wger) con músculos primarios y secundarios, patrón de movimiento, equipo e instrucciones |
| 6 | Historial, gráficas de 1RM estimado, **volumen semanal por músculo frente al objetivo científico** |
| 7 | Récords personales con celebración visual |
| 8 | Calculadora de discos y de 1RM; generador de calentamiento |
| 9 | Medidas corporales y fotos de progreso (**solo locales** por defecto) |
| 10 | **Offline-first** + cuenta en Supabase con sincronización y copia de seguridad |
| 11 | Importación CSV desde Strong y Hevy; exportación CSV/JSON |
| 12 | Botón **"¿Por qué?"** con la cita científica en cada sugerencia |
| 13 | Actualizador integrado (distribución propia, sección 7) |

### 🟡 Fase 2: diferenciación
| # | Característica |
|---|---|
| 14 | Progresión automática y detección de estancamiento |
| 15 | **Readiness Score** con Health Connect (sueño, FC en reposo, HRV, pasos) |
| 16 | Mapa de calor muscular: recuperación por músculo según el volumen y el tiempo |
| 17 | Registro por voz ("cien kilos, ocho repeticiones") |
| 18 | Widgets (Glance): siguiente entreno, racha, volumen semanal |
| 19 | Nutrición ligera: proteína y calorías, escáner de código de barras (Open Food Facts) y alertas cruzadas con el rendimiento |
| 20 | Minutos de cardio semanales frente a la meta de la OMS (150–300 min) |
| 21 | Perfiles de equipamiento y **"máquina ocupada"**: sustituto equivalente en un toque |

### 🔵 Fase 3: innovación
| # | Característica |
|---|---|
| 22 | **Corrección de técnica con la cámara** (ML Kit Pose Detection en el dispositivo): conteo de repeticiones, rango de movimiento, alertas de técnica, velocidad básica de la barra |
| 23 | **Ghost Mode**: competir contra tu "yo" de hace 4, 8 o 12 semanas |
| 24 | Gamificación sana: rachas que perdonan los días de descanso planificados, niveles por músculo, logros de constancia |
| 25 | **Escuadras** privadas (2–8 personas) con retos semanales (Supabase Realtime) |
| 26 | Tarjetas para compartir entrenos como imagen |
| 27 | Coach con IA conversacional (opcional; sección 8.2) |
| 28 | App de Wear OS (ver la limitación de distribución en la sección 7.4) |

### ⚪ Fase 4: sostenibilidad (opcional)
Donaciones · temas cosméticos · modo entrenador (un coach gestiona a varios clientes).

---

## 5. Arquitectura técnica

### 5.1 Principios
- **Offline-first**: **Room** es la fuente de verdad local y Supabase es el respaldo, la sincronización y la capa social. La app funciona al 100 % sin internet.
- **Clean Architecture + MVVM + UDF** (flujo de datos unidireccional), con multi-módulo.
- La lógica del motor de rutinas va en Kotlin puro (`core:domain`), así se puede probar con tests unitarios sin Android.

### 5.2 Módulos
```
app/                       → entrada, navegación, tema, DI raíz
core/
  ├─ model/                → modelos de dominio (Kotlin puro)
  ├─ domain/               → casos de uso
  ├─ engine/               → ⭐ motor de rutinas + progresión + reglas de evidencia (Kotlin puro)
  ├─ evidence/             → catálogo de reglas y citas ("¿Por qué?")
  ├─ database/             → Room: entidades, DAOs, migraciones
  ├─ network/              → cliente supabase-kt
  ├─ sync/                 → motor de sincronización (outbox + WorkManager)
  ├─ data/                 → repositorios (combinan Room + sync)
  ├─ health/               → Health Connect
  ├─ designsystem/         → componentes Compose + tema
  └─ updater/              → actualizador de APK propio
feature/
  ├─ onboarding/           → PAR-Q+, cuestionario
  ├─ generator/            → asistente de rutinas
  ├─ workout/              → sesión en vivo, temporizador
  ├─ exercises/            → biblioteca
  ├─ routines/             → gestión de rutinas
  ├─ progress/             → gráficas, PRs, medidas
  ├─ readiness/            → (Fase 2)
  ├─ nutrition/            → (Fase 2)
  ├─ formcheck/            → (Fase 3) CameraX + ML Kit
  └─ social/               → (Fase 3) escuadras
widget/                    → Glance
wear/                      → (Fase 3) Wear OS
```

### 5.3 Estrategia de sincronización con Supabase
- Cada tabla sincronizable tiene `id UUID` (generado en el cliente), `user_id`, `updated_at` y `deleted_at` (borrado lógico).
- **Patrón outbox**: cada cambio local se encola en una tabla `pending_changes`. Un `SyncWorker` de WorkManager (con red disponible) hace *push* con upsert y después *pull* de lo que tenga `updated_at > last_sync`.
- **Conflictos**: gana la última escritura por `updated_at`. En las series de un entreno los conflictos son casi imposibles, porque cada usuario solo edita lo suyo.
- **Alternativa evaluada**: PowerSync tiene un conector para Supabase, pero su SDK de Kotlin consta como alpha o beta y su coste no está confirmado. Por eso se usa un **sync propio**, que es gratis y no depende de nadie.

---

## 6. Base de datos en Supabase

### 6.1 Servicios de Supabase a utilizar
| Servicio | Uso |
|---|---|
| **Postgres** | Datos de usuario y catálogo de ejercicios |
| **Auth** | Email/contraseña y Google (Credential Manager); también modo anónimo para probar sin registrarse |
| **Row Level Security** | Cada usuario solo ve sus datos |
| **Realtime** | Escuadras y retos (Fase 3) |
| **Storage** | Avatares y miniaturas de ejercicios. Las fotos de progreso son locales por defecto (privacidad y 1 GB de límite) |
| **Edge Functions** | Resumen semanal, puntuación de retos, endpoint de versión de la app |
| **pg_cron** | Cierre semanal de retos y limpieza |

### 6.2 Esquema (SQL simplificado)

```sql
-- ===== Catálogo público (solo lectura para clientes) =====
create table muscle (
  id smallint primary key,
  name_es text not null,
  name_en text not null,
  body_region text not null           -- upper / lower / core
);

create table equipment (
  id smallint primary key,
  name_es text not null
);

create table exercise (
  id uuid primary key default gen_random_uuid(),
  name_es text not null,
  name_en text,
  movement_pattern text not null,     -- squat, hinge, h_push, v_push, h_pull, v_pull, lunge, core, isolation
  mechanic text not null,             -- compound / isolation
  level text not null,                -- beginner / intermediate / advanced
  instructions_es text,
  contraindications text[],           -- shoulder, knee, lower_back...
  source text default 'wger',         -- atribución CC-BY-SA
  owner_id uuid references auth.users, -- null = catálogo; no null = ejercicio personalizado
  updated_at timestamptz default now(),
  deleted_at timestamptz
);

create table exercise_muscle (
  exercise_id uuid references exercise on delete cascade,
  muscle_id smallint references muscle,
  role text not null check (role in ('primary','secondary')), -- secondary = 0.5 serie
  primary key (exercise_id, muscle_id)
);

create table exercise_equipment (
  exercise_id uuid references exercise on delete cascade,
  equipment_id smallint references equipment,
  primary key (exercise_id, equipment_id)
);

create table evidence_rule (            -- reglas citables ("¿Por qué?")
  code text primary key,                -- p. ej. 'FREQ_2X'
  statement_es text not null,
  evidence_level text not null check (evidence_level in ('high','moderate','low')),
  citation text not null,
  url text
);

-- ===== Datos del usuario =====
create table profile (
  id uuid primary key references auth.users on delete cascade,
  display_name text,
  birth_year smallint,
  experience text,
  goal text,
  days_per_week smallint,
  session_minutes smallint,
  unit_system text default 'metric',
  parq_completed_at timestamptz,
  parq_flagged boolean default false,   -- requiere aviso médico
  injuries text[],
  updated_at timestamptz default now()
);

create table routine (
  id uuid primary key,
  user_id uuid not null references auth.users on delete cascade,
  name text not null,
  origin text not null,                 -- generated / template / manual
  generator_params jsonb,               -- entradas del cuestionario
  active boolean default false,
  updated_at timestamptz default now(),
  deleted_at timestamptz
);

create table routine_day (
  id uuid primary key,
  routine_id uuid not null references routine on delete cascade,
  user_id uuid not null,
  position smallint not null,
  name text not null,                   -- "Upper A"
  updated_at timestamptz default now(),
  deleted_at timestamptz
);

create table routine_exercise (
  id uuid primary key,
  routine_day_id uuid not null references routine_day on delete cascade,
  user_id uuid not null,
  exercise_id uuid not null references exercise,
  position smallint not null,
  sets smallint not null,
  rep_min smallint not null,
  rep_max smallint not null,
  target_rir smallint,
  rest_seconds smallint,
  superset_group smallint,
  rule_codes text[],                    -- reglas que justifican la prescripción
  updated_at timestamptz default now(),
  deleted_at timestamptz
);

create table workout (                  -- sesión realizada
  id uuid primary key,
  user_id uuid not null references auth.users on delete cascade,
  routine_day_id uuid references routine_day,
  started_at timestamptz not null,
  ended_at timestamptz,
  readiness_score smallint,
  notes text,
  updated_at timestamptz default now(),
  deleted_at timestamptz
);

create table workout_set (
  id uuid primary key,
  workout_id uuid not null references workout on delete cascade,
  user_id uuid not null,
  exercise_id uuid not null references exercise,
  position smallint not null,
  set_type text default 'working',      -- warmup / working / drop / failure
  weight_kg numeric(6,2),
  reps smallint,
  rir smallint,
  rpe numeric(3,1),
  completed_at timestamptz,
  updated_at timestamptz default now(),
  deleted_at timestamptz
);

create table personal_record (
  id uuid primary key,
  user_id uuid not null references auth.users on delete cascade,
  exercise_id uuid not null references exercise,
  kind text not null,                   -- e1rm / max_weight / max_reps / max_volume
  value numeric not null,
  workout_set_id uuid references workout_set,
  achieved_at timestamptz not null,
  updated_at timestamptz default now()
);

create table body_measurement (
  id uuid primary key,
  user_id uuid not null references auth.users on delete cascade,
  measured_at date not null,
  weight_kg numeric(5,2),
  body_fat_pct numeric(4,1),
  waist_cm numeric(5,1),
  extra jsonb,
  updated_at timestamptz default now(),
  deleted_at timestamptz
);

create table nutrition_log (            -- Fase 2
  id uuid primary key,
  user_id uuid not null references auth.users on delete cascade,
  logged_on date not null,
  protein_g numeric(6,1),
  kcal integer,
  source text,                          -- manual / barcode
  updated_at timestamptz default now(),
  deleted_at timestamptz
);

-- ===== Social (Fase 3) =====
create table squad (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  owner_id uuid not null references auth.users,
  invite_code text unique not null,
  created_at timestamptz default now()
);

create table squad_member (
  squad_id uuid references squad on delete cascade,
  user_id uuid references auth.users on delete cascade,
  joined_at timestamptz default now(),
  primary key (squad_id, user_id)
);

create table challenge (
  id uuid primary key default gen_random_uuid(),
  squad_id uuid references squad on delete cascade,
  metric text not null,                 -- sessions / volume / streak
  starts_on date not null,
  ends_on date not null
);

create table achievement (
  code text primary key,
  name_es text,
  description_es text
);

create table user_achievement (
  user_id uuid references auth.users on delete cascade,
  code text references achievement,
  unlocked_at timestamptz default now(),
  primary key (user_id, code)
);

-- ===== Distribución propia =====
create table app_release (
  version_code integer primary key,
  version_name text not null,
  min_supported_code integer not null,  -- forzar actualización si la app es más vieja
  apk_url text not null,                -- GitHub Releases
  sha256 text not null,                 -- verificación de integridad
  changelog_es text,
  published_at timestamptz default now()
);
```

### 6.3 Seguridad con RLS (patrón para todas las tablas de usuario)
```sql
alter table workout enable row level security;

create policy "own rows" on workout
  for all using (auth.uid() = user_id)
  with check (auth.uid() = user_id);

-- Catálogo: lectura pública, escritura solo para service_role
alter table exercise enable row level security;

create policy "read catalog or own" on exercise
  for select using (owner_id is null or owner_id = auth.uid());

create policy "write own custom" on exercise
  for insert with check (owner_id = auth.uid());

-- app_release y evidence_rule: solo select para anon
```
- Índices: `(user_id, updated_at)` en cada tabla sincronizable; `workout_set(exercise_id, user_id)` para gráficas y récords.
- Las migraciones se versionan con la **Supabase CLI** (`supabase/migrations/`) y hay un entorno local con `supabase start` (Docker, gratis).

### 6.4 Límites del plan gratuito y cómo vivir con ellos
| Límite (verificar en supabase.com/pricing) | Impacto | Mitigación |
|---|---|---|
| 500 MB de base de datos | ~cientos de miles de series | Fotos fuera de la BD; catálogo compacto |
| 50 000 MAU | Muy holgado al inicio | — |
| 1 GB de Storage | Limitado | Fotos de progreso solo en local por defecto |
| **Pausa tras 1 semana sin actividad** | La sincronización falla si nadie usa la app | Como la app es offline-first, sigue funcionando. Opcional: un ping semanal con GitHub Actions (cron gratuito) durante la beta |
| 2 proyectos activos | — | 1 proyecto `prod` + entorno local con la CLI para desarrollo |

---

## 7. Distribución propia

### 7.1 ⚠️ Cambio importante de Google: verificación de desarrolladores (2026–2027)
Google exige ahora que **toda app instalada en un Android certificado provenga de un desarrollador verificado, aunque se instale fuera de Play Store**:
- Se aplica desde el **30 de septiembre de 2026** en Brasil, Indonesia, Singapur y Tailandia, y llega **al resto del mundo en 2027**.
- **Cuenta de distribución limitada** (estudiantes y aficionados): **gratis** y sin documento de identidad, pero solo para **20 dispositivos autorizados** (algunas páginas oficiales dicen 50).
- **Cuenta de distribución completa**: **25 USD de pago único**, con verificación de identidad. Es la única opción para distribuir de forma pública y masiva.
- **ADB sigue funcionando sin restricciones** para instalar en tus propios dispositivos de desarrollo.
- Google ha anunciado un flujo "avanzado" para que usuarios expertos instalen apps no verificadas.
- **La elección de cuenta es permanente**: se puede migrar de limitada a completa, pero no al revés.

**Estrategia recomendada (coste $0 hasta el lanzamiento público):**
| Etapa | Método | Coste |
|---|---|---|
| Desarrollo | ADB / Android Studio en tus dispositivos | $0 |
| Beta cerrada (≤ 20 testers) | Cuenta de **distribución limitada** + APK propio | $0 |
| Lanzamiento público (regiones aún sin aplicar la norma) | APK sin verificar desde la web propia | $0, pero tiene fecha de caducidad (2027) |
| Lanzamiento público a largo plazo | Cuenta de distribución completa | **25 USD únicos** (inevitable para un alcance masivo) |

> Confirma tu región y las fechas vigentes en developer.android.com/developer-verification antes de lanzar.

### 7.2 Canales de distribución gratuitos
1. **GitHub Releases**: alojamiento del APK firmado, gratis e ilimitado en repos públicos.
2. **Web propia en GitHub Pages**: página de descarga, guía de instalación, política de privacidad y changelog.
3. **Obtainium**: los usuarios avanzados reciben actualizaciones directamente desde GitHub Releases.
4. **F-Droid / IzzyOnDroid** (opcional): requieren código abierto y sin dependencias propietarias. ML Kit y los Google Play Services lo complican, así que no son prioritarios.

### 7.3 Actualizador integrado (`core:updater`)
1. Al abrir la app (y una vez al día con WorkManager) se consulta `app_release` en Supabase.
2. Si `version_code` es mayor que el actual, se muestra un diálogo con el changelog. Si la versión actual es menor que `min_supported_code`, la actualización es obligatoria.
3. El APK se descarga con `DownloadManager` y se **verifica su SHA-256** antes de instalarlo.
4. Se instala con `PackageInstaller` (permiso `REQUEST_INSTALL_PACKAGES`; el usuario autoriza la fuente una sola vez).
5. **Firma**: un keystore propio (RSA 4096), con copia de seguridad fuera del repositorio. **Si se pierde, los usuarios no podrán actualizar.** Se usa el esquema de firma v2/v3.

### 7.4 Limitaciones de la distribución propia
- **Wear OS**: instalar APKs en un reloj fuera de Play Store exige ADB, así que no es viable para el público general. Queda como función experimental hasta tener Play Store.
- **Health Connect**: funciona con apps fuera de Play, pero exige declarar los permisos y tener una **actividad de política de privacidad** (intent de justificación) dentro de la app.
- Algunos usuarios desconfían de instalar APKs. Hace falta una página de instalación clara, con capturas y el hash publicado.

### 7.5 Pipeline de publicación (GitHub Actions, gratis)
```
push tag v1.2.0 →
  ├─ lint + detekt + tests unitarios
  ├─ build release (R8 activado)
  ├─ firma con el keystore (secreto cifrado de GitHub)
  ├─ calcular SHA-256
  ├─ crear el GitHub Release con el APK + changelog
  └─ insertar fila en app_release (Supabase, mediante service key en secretos)
```

---

## 8. Stack 100 % gratuito y riesgos de coste

### 8.1 Stack
| Capa | Tecnología | Coste |
|---|---|---|
| IDE | Android Studio | Gratis |
| Lenguaje | Kotlin 2.x, Coroutines, Flow, kotlinx.serialization | Gratis |
| UI | Jetpack Compose + Material 3 (dynamic color) | Gratis |
| DI | Hilt | Gratis |
| BD local | Room + DataStore | Gratis |
| Backend | **Supabase** (plan Free) + **supabase-kt** (cliente oficial de la comunidad: Auth, Postgrest, Realtime, Storage, Functions) | Gratis con límites |
| HTTP | Ktor client (lo usa supabase-kt) | Gratis |
| Navegación | Navigation Compose (type-safe) | Gratis |
| Gráficas | Vico | Gratis (OSS) |
| Segundo plano | WorkManager | Gratis |
| Salud | Health Connect | Gratis |
| Cámara/IA | CameraX + ML Kit Pose Detection / Barcode | Gratis (en el dispositivo) |
| Voz | SpeechRecognizer | Gratis |
| Imágenes | Coil | Gratis |
| Widgets | Glance | Gratis |
| Errores en producción | **ACRA** (OSS) → Edge Function de Supabase, o Sentry Developer (gratis) | Gratis |
| Ejercicios | **wger** (datos abiertos, CC-BY-SA, con atribución) | Gratis |
| Alimentos | Open Food Facts (ODbL), USDA FoodData Central | Gratis |
| CI/CD | GitHub Actions | Gratis (repo público) |
| Distribución | GitHub Releases + GitHub Pages | Gratis |
| Diseño | Figma (plan gratuito), Material Symbols | Gratis |
| Calidad | ktlint, detekt, JUnit5, Turbine, MockK, Compose UI Test | Gratis |

### 8.2 Puntos de posible pago y su mitigación
| Riesgo | Mitigación |
|---|---|
| Distribución pública masiva desde 2027 | **25 USD únicos**: es el único coste realmente inevitable a largo plazo (sección 7.1) |
| Supabase supera el plan gratuito | Offline-first: la nube solo para sync y social. Monitorizar el uso desde el panel |
| IA conversacional | 1) **Motor de reglas local** (por defecto). 2) Gemini Nano en el dispositivo (gratis; solo móviles compatibles). 3) Nivel gratuito de la API de Gemini (con límite de peticiones; los datos pueden usarse para entrenar, así que hay que avisar al usuario) |
| Imágenes y GIFs de ejercicios | No usar ExerciseDB ni MuscleWiki sin licencia. Usar ilustraciones vectoriales propias o CC0 |
| Repo privado en GitHub Actions | 2 000 min/mes gratis. Si no alcanza, hacer el repo público o compilar en local |

---

## 9. Seguridad, privacidad y aspectos legales
- **Datos de salud = datos sensibles.** Hay que cumplir los principios del RGPD y de la ley de protección de datos local: consentimiento explícito, finalidad limitada, derecho de acceso y de borrado.
- **Borrar cuenta** desde la app: una Edge Function borra `auth.users` y todo se elimina en cascada.
- **Exportar todos mis datos** en JSON.
- Las fotos de progreso son locales por defecto; subirlas es opcional.
- **Nunca** incluir la `service_role` key en el APK. Solo la `anon` key + RLS.
- Tokens guardados con `EncryptedSharedPreferences` / DataStore cifrado.
- **Política de privacidad y términos** publicados en GitHub Pages y enlazados dentro de la app (necesario para Health Connect).
- Aviso médico: "No sustituye el consejo profesional", más el PAR-Q+.
- Atribución de wger (CC-BY-SA) y Open Food Facts (ODbL) en la pantalla "Acerca de".

---

## 10. Calidad y pruebas
| Nivel | Qué | Herramienta |
|---|---|---|
| Unitarias | **Motor de rutinas**: frecuencia ≥ 2, volumen dentro de los rangos, filtros de lesión y tiempo | JUnit5 + tests basados en propiedades (Kotest) |
| Unitarias | Progresión, 1RM estimado, conteo de series fraccionales | JUnit5 |
| Integración | DAOs de Room, sincronización con outbox | Room in-memory, Turbine |
| Backend | Políticas RLS (un usuario no puede leer a otro) | Supabase CLI local + pgTAP |
| UI | Flujos críticos: onboarding, registrar una serie, generar una rutina | Compose UI Test |
| Rendimiento | Arranque en frío < 1.5 s; registrar una serie < 2 s | Macrobenchmark, Baseline Profiles |
| Beta | 10–20 usuarios reales | Cuenta de distribución limitada |

**Validación científica:** un profesional certificado (CSCS, ACSM-CPT o un fisioterapeuta) revisará las reglas del motor y las plantillas antes del lanzamiento público. Puede buscarse de forma gratuita a través de universidades o comunidades.

---

## 11. Hoja de ruta detallada

### Fase -1: diseño de referencia (1–2 semanas)
Seis pantallas de alta fidelidad en **Figma**. Son la referencia visual obligatoria para el desarrollo y fijan el sistema visual (colores, tipografía, espaciado, componentes).
📐 Archivo: [GymApp — Diseños de referencia (Fase -1)](https://www.figma.com/design/tALoHwpjSYoD74jdy52ORH)

**Sistema visual definido**
- Tema oscuro. Fondo `#0E0F12`, superficies `#17191E` y `#20232A`, borde `#2A2E37`.
- Primario lima `#C6F432` (acción y progreso). Teal `#3DD6C4` (evidencia). Ámbar `#FFB547` (aviso / bajo el mínimo). Coral `#FF6B4A` (récords y racha).
- Tipografía Inter. Pantalla Android de 360×800 dp. Radios de 12, 16 y 20. Botones de 52 dp.
- Tokens en las variables de Figma `GymApp/Color` (12 colores).
- Componentes: `StatusBar`, `BottomNav`, `Button`, `Chip`, `EvidenceBadge`.

- [x] Sistema visual: paleta, tipografía, radios, tokens y componentes
- [x] 1. **Onboarding / Objetivos**: cuestionario del generador (objetivo, días, equipo)
- [x] 2. **Inicio (Hoy)**: Readiness Score, entreno del día, racha, volumen semanal
- [x] 3. **Rutina generada**: división y días, banner de evidencia y botón "¿Por qué?"
- [x] 4. **Entreno en vivo**: registro en un toque, sugerencia de progresión, descanso, dictado por voz
- [x] 5. **Progreso**: 1RM estimado, series por músculo frente a la zona objetivo, récords
- [x] 6. **Ejercicio / "¿Por qué?"**: detalle del ejercicio y hoja de evidencia con niveles
- [ ] Revisión de accesibilidad: contraste AA y objetivos táctiles ≥ 48 dp
- [ ] Traspaso a Compose: tokens de color y tipografía → `core:designsystem`

### Fase 0: preparación (1–2 semanas)
- [x] Repo Git local + README *(pendiente: crear el repo en GitHub y elegir licencia)*
- [x] Proyecto Android multi-módulo + version catalog (AGP 9.0.1, Kotlin 2.3, Compose BOM 2026.09.00) *(los convention plugins se añaden cuando haya más módulos Android, en la Fase 1)*
- [x] Design system en Compose: tokens de Figma, tipografía, formas, `GymButton`, `GymChip`, `EvidenceBadge` *(pendiente: empaquetar la fuente Inter)*
- [x] Migraciones de Supabase: esquema completo, RLS, triggers, perfil automático *(pendiente: crear el proyecto y aplicarlas)*
- [x] Script de importación de wger → `supabase/seed_exercises.sql` *(pendiente: ejecutarlo y revisar las traducciones)*
- [x] `evidence_rule` sembrada (17 reglas), con un test que la sincroniza con `EvidenceCatalog.kt`
- [x] Núcleo del motor: `SplitSelector`, `VolumeTargets`, `FractionalVolume` + tests
- [x] CI en GitHub Actions: tests, APK debug, comprobación del importador *(detekt/ktlint en la Fase 1)*
- [ ] Primera compilación verificada (requiere instalar el Android SDK)

### Fase 1: MVP (8–10 semanas)
- [ ] Room + repositorios + sincronización con outbox
- [ ] Auth (email, Google, anónimo) con supabase-kt
- [ ] Onboarding con PAR-Q+ y cuestionario
- [ ] **`core:engine`: generador de rutinas + tests exhaustivos**
- [ ] Biblioteca de ejercicios, rutinas manuales y plantillas
- [ ] Sesión en vivo: registro en 1 toque, temporizador, RIR
- [ ] Historial, gráficas, récords, volumen por músculo frente al objetivo
- [ ] Medidas corporales, importación/exportación CSV
- [ ] Pantalla "¿Por qué?" con las citas
- [ ] Actualizador integrado + pipeline de releases
- [ ] **Beta cerrada** (cuenta de distribución limitada, ≤ 20 testers)

### Fase 2: diferenciación (6–8 semanas)
- [ ] Progresión automática y detección de estancamiento
- [ ] Health Connect + Readiness Score
- [ ] Mapa de calor muscular
- [ ] Registro por voz, widgets
- [ ] Nutrición ligera + escáner
- [ ] Cardio frente a la meta de la OMS; perfiles de equipamiento y "máquina ocupada"

### Fase 3: innovación (8–12 semanas)
- [ ] Corrección de técnica con la cámara (empezando por sentadilla, press de banca y peso muerto)
- [ ] Ghost Mode
- [ ] Gamificación y logros
- [ ] Escuadras y retos (Realtime + pg_cron)
- [ ] Tarjetas para compartir
- [ ] Coach con IA (motor de reglas → Gemini Nano opcional)

### Fase 4: lanzamiento público
- [ ] Revisión científica externa
- [ ] Web de descarga, política de privacidad, guía de instalación
- [ ] Decidir la cuenta de distribución completa (25 USD) según la región y la fecha
- [ ] Opcional: Play Store (reutiliza la misma cuenta)

---

## 12. Métricas de éxito
| Métrica | Objetivo |
|---|---|
| Tiempo para registrar una serie | < 2 s |
| Usuarios que completan la semana 1 de la rutina generada | > 60 % |
| Retención D30 | > 25 % |
| Usuarios que cumplen ≥ 2 sesiones/semana (mínimo de la OMS) | > 50 % de los activos |
| Crash-free rate | > 99.5 % |
| Base de datos de Supabase | < 70 % del límite gratuito |

---

## 13. Fuentes

**Mercado**
- [Unstar: What users really want (2026)](https://unstar.app/blog/health-fitness-app-reviews-what-users-really-want-2026)
- [Jefit: Fitbod vs Strong vs Jefit vs Hevy](https://www.jefit.com/blog/fitbod-vs-strong-vs-jefit-vs-hevy)
- [Jefit: Best workout apps 2026](https://www.jefit.com/blog/best-workout-apps-for-2026-top-7-options-tested-and-reviewed)
- [Alpha Progression: Best gym apps](https://alphaprogression.com/en/blog/best-gym-apps)
- [BarBend: Best workout apps](https://barbend.com/best-workout-apps/)
- [Hevy vs Strong](https://www.hevyapp.com/compare/strong/)
- [Sensai: Hevy vs Strong vs Fitbod vs Jefit](https://www.sensai.fit/blog/hevy-vs-strong-vs-fitbod-vs-jefit)
- [Jeera: Best workout tracker apps](https://jeera-landing.pages.dev/blog/best-workout-tracker-apps)
- [Grand View Research](https://grandviewresearch.com/industry-analysis/fitness-app-market)
- [Future Market Insights](https://www.futuremarketinsights.com/reports/fitness-apps-market)
- [Fortune Business Insights](https://www.fortunebusinessinsights.com/fitness-app-market-116380)
- [eMarketer: AI and health apps](https://www.emarketer.com/content/ai-will-power-next-phase-of-health-app-growth)
- [Global Growth Insights](https://www.globalgrowthinsights.com/market-reports/fitness-app-market-122458)

**Ciencia del entrenamiento**
- [ACSM: Resistance Training Guidelines Update 2026](https://acsm.org/resistance-training-guidelines-update-2026/)
- [OMS: Actividad física](https://who.int/initiatives/behealthy/physical-activity) · [Directrices OMS 2020 (NCBI)](https://www.ncbi.nlm.nih.gov/books/NBK566048/)
- [Schoenfeld et al. 2017: volumen e hipertrofia](https://www.pubmed.gov/27433992/)
- [Schoenfeld et al. 2017: volumen y fuerza](https://pubmed.ncbi.nlm.nih.gov/28755103/)
- [Revisión de "hard sets": 12–20 series semanales](https://pmc.ncbi.nlm.nih.gov/articles/PMC8884877)
- [Pelland et al. 2024: meta-regresiones de volumen y frecuencia (preprint)](https://sportrxiv.org/index.php/server/preprint/view/460)
- [Singer et al. 2024: descanso entre series e hipertrofia](https://pubmed.ncbi.nlm.nih.gov/39205815/)
- NSCA: *Essentials of Strength Training and Conditioning*, 4.ª ed. (Human Kinetics)
- PAR-Q+: eparmedx.com

**Técnico y distribución**
- [Supabase Pricing](https://supabase.com/pricing) · [Billing en Supabase](https://supabase.com/docs/guides/platform/billing-on-supabase.md)
- [supabase-kt](https://github.com/supabase-community/supabase-kt) · [PowerSync Kotlin](https://github.com/powersync-ja/powersync-kotlin)
- [Android developer verification (guías)](https://developer.android.com/developer-verification/guides) · [Distribución limitada](https://developer.android.com/developer-verification/guides/limited-distribution) · [Elegir distribución](https://support.google.com/android-developer-console/answer/16640817) · [Blog de Android Developers, marzo 2026](https://android-developers.googleblog.com/2026/03/android-developer-verification-rolling-out-to-all-developers.html)
- [wger](https://apis.io/providers/wger/) · [exercemus/exercises](https://github.com/exercemus/exercises)

> **Notas de rigor**
> - Las cifras del ACSM 2026 proceden de los resúmenes oficiales del ACSM. Antes de cerrar el motor hay que validarlas contra el artículo completo en *MSSE*.
> - Pelland et al. es un preprint con una versión revisada en 2026; las cifras de ~30 series son orientativas.
> - Los límites de Supabase y las fechas de verificación de Google cambian: revisar las páginas oficiales antes de cada fase.
> - Muchas comparativas de apps están escritas por competidores, así que se usan como orientación, no como evidencia.
