# GymApp

App de gimnasio para Android (Kotlin + Jetpack Compose) con rutinas automáticas basadas en evidencia científica (ACSM 2026, OMS, NSCA), funcionamiento offline-first, backend en Supabase y distribución propia.

- 📋 Plan completo: [PLAN.md](PLAN.md)
- 📐 Diseños de referencia (Fase -1): [Figma](https://www.figma.com/design/tALoHwpjSYoD74jdy52ORH)

## Estado

**Fase 0: preparación.** Ya incluye:
- El proyecto multi-módulo.
- El design system con los tokens de Figma.
- El núcleo del motor de rutinas (divisiones, volumen, series fraccionales) con tests.
- El esquema de Supabase con RLS.
- El importador del catálogo de wger.
- La CI.

## Estructura

```
app/                  Punto de entrada (pantalla temporal de muestra del design system)
core/model/           Modelos de dominio — Kotlin puro
core/evidence/        Catálogo de reglas científicas citables ("¿Por qué?") — Kotlin puro
core/engine/          Motor de rutinas (SplitSelector, VolumeTargets, FractionalVolume) — Kotlin puro
core/designsystem/    Tema Compose + componentes (GymButton, GymChip, EvidenceBadge)
supabase/migrations/  Esquema y políticas RLS
supabase/seed.sql     Músculos, equipo, reglas de evidencia, logros
tools/wger_import/    Genera supabase/seed_exercises.sql desde wger.de
```

## Requisitos (todos gratuitos)

- **Android Studio** (incluye el JDK). Al abrir el proyecto por primera vez, instala el **Android SDK 36** con el asistente.
- **Python 3** para el importador de ejercicios.
- **Supabase**: cuenta gratuita, o la CLI con Docker para trabajar en local.

## Primeros pasos

1. Abre la carpeta en Android Studio y deja que sincronice. Usará Gradle 9.1.0 según `gradle/wrapper/gradle-wrapper.properties`.
2. Genera el wrapper de Gradle desde la terminal de Android Studio, una sola vez, y súbelo al repositorio:
   ```bash
   gradle wrapper --gradle-version 9.1.0
   ```
   Si no tienes `gradle` instalado, usa *Tools ▸ Gradle ▸ Generate Gradle Wrapper*, o la tarea `wrapper` en el panel de Gradle.
3. Ejecuta los tests: `./gradlew :core:engine:test :core:evidence:test`
4. Ejecuta la app en un emulador o dispositivo: `./gradlew :app:installDebug`

## Supabase

Con la CLI (requiere Docker):

```bash
supabase init        # crea supabase/config.toml (conserva migrations/ y seed.sql)
supabase start
supabase db reset    # aplica migraciones + seed.sql
```

Sin la CLI, pega en el *SQL Editor* del panel, en este orden:
1. `supabase/migrations/20261215000000_schema.sql`
2. `supabase/migrations/20261215000100_rls.sql`
3. `supabase/seed.sql`

> La app solo usará la **anon key**. La `service_role` key nunca debe estar en el APK ni en el repositorio.

## Catálogo de ejercicios (wger)

```bash
python3 -I tools/wger_import/import_wger.py
```

Genera `supabase/seed_exercises.sql`, que se ejecuta después de `seed.sql`. Los datos de wger tienen licencia **CC-BY-SA**: hay que mantener la atribución en la pantalla "Acerca de". Los patrones de movimiento se asignan con heurísticas y quedan con `review_status = 'pending'` hasta revisarlos.

## Coherencia de las reglas de evidencia

`core/evidence/EvidenceCatalog.kt` y `supabase/seed.sql` deben tener los mismos códigos de regla. `EvidenceCatalogTest` falla si dejan de coincidir.
