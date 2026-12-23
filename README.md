# GymApp

App de gimnasio para Android (Kotlin + Jetpack Compose) con rutinas automáticas basadas en evidencia científica (ACSM 2026, OMS, NSCA), funcionamiento offline-first, backend en Supabase y distribución propia.

- 📋 Plan completo: [PLAN.md](PLAN.md)
- 📐 Diseños de referencia (Fase -1): [Figma](https://www.figma.com/design/tALoHwpjSYoD74jdy52ORH)

## Estado

**Fase 1 en curso.** Hecho: generador de rutinas con su pantalla, y base de datos local (Room) con sincronización a Supabase. Fase 0, ya completa:
- El proyecto multi-módulo.
- El design system con los tokens de Figma.
- El núcleo del motor de rutinas (divisiones, volumen, series fraccionales) con tests.
- El esquema de Supabase con RLS.
- El importador del catálogo de wger.
- La CI.

## Estructura

```
app/                  Punto de entrada: pantalla del generador de rutinas
core/model/           Modelos de dominio — Kotlin puro
core/evidence/        Catálogo de reglas científicas citables ("¿Por qué?") — Kotlin puro
core/engine/          Motor de rutinas (generador, catálogo base de ejercicios) — Kotlin puro
core/data/            Room, repositorios y sincronización con Supabase (outbox + WorkManager)
core/designsystem/    Tema Compose + componentes (GymButton, GymChip, EvidenceBadge)
core/updater/         Actualizador de la distribución propia: descarga, verifica e instala el APK
supabase/migrations/  Esquema y políticas RLS
supabase/functions/   Edge Functions (delete-account: borrar la cuenta y sus archivos)
docs/legal/           Política de privacidad y términos (la app los empaqueta; también para GitHub Pages)
supabase/seed.sql     Músculos, equipo, reglas de evidencia, logros
supabase/seed_base_exercises.sql  Catálogo base de la app (generado)
tools/wger_import/    Genera supabase/seed_exercises.sql desde wger.de
tools/base_exercises/ Genera supabase/seed_base_exercises.sql desde el catálogo Kotlin
tools/release/        Crear la clave de firma y registrar versiones en Supabase
```

## Requisitos (todos gratuitos)

- **Android Studio** (incluye el JDK). Hace falta la plataforma **Android 37 (API 37)** del SDK; si falta, Gradle la descarga al compilar.
- **Python 3** para el importador de ejercicios.
- **Supabase**: cuenta gratuita, o la CLI con Docker para trabajar en local.

## Primeros pasos

1. Abre la carpeta en Android Studio y deja que sincronice. El wrapper descarga Gradle 9.3.1 y comprueba su SHA-256.
   Desde una terminal, usa el JDK de Android Studio: `export JAVA_HOME=/opt/android-studio/jbr` (o la ruta de tu instalación).
2. Si compilas fuera de Android Studio, crea `local.properties` con `sdk.dir=/ruta/a/Android/Sdk` (no se sube al repositorio).
3. Ejecuta los tests: `./gradlew :core:engine:test :core:evidence:test :core:data:testDebugUnitTest`
5. Compila el APK: `./gradlew :app:assembleDebug` (queda en `app/build/outputs/apk/debug/`)
6. Ejecuta la app en un emulador o dispositivo: `./gradlew :app:installDebug`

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
4. `supabase/seed_base_exercises.sql`

Con la CLI, añade `seed_base_exercises.sql` a `[db.seed] sql_paths` en `supabase/config.toml`.

Para que la app sincronice, añade a `local.properties` (no se sube al repositorio):

```properties
supabase.url=https://TU-PROYECTO.supabase.co
supabase.anonKey=TU_ANON_KEY
```

Sin estas líneas la app funciona solo en local. La sincronización empieza cuando hay una sesión iniciada.

### Borrar la cuenta (Edge Function)

*Acerca de y privacidad ▸ Borrar mi cuenta* llama a `supabase/functions/delete-account`. La función:
1. comprueba la sesión de quien llama;
2. borra sus archivos de Storage;
3. borra el usuario, y todas sus tablas se borran en cascada.

Despliégala una vez con la CLI:
```bash
supabase functions deploy delete-account
```
La `service_role` la pone Supabase en el entorno de la función: no hay que configurar nada más. Para probar el borrado de archivos sin servidor: `cd supabase/functions/delete-account && deno test files_test.ts`.

### Inicio de sesión

La app ofrece correo y contraseña, Google, invitado (cuenta anónima) y «solo en este móvil». Todo es gratuito. En el panel de Supabase, en *Authentication*:

1. **Correo:** viene activado. Supabase envía un correo de confirmación al crear la cuenta. Su servidor de correo de prueba tiene un límite bajo de envíos por hora; para la beta conviene configurar un SMTP propio (hay planes gratuitos).
2. **Invitado:** activa *Allow anonymous sign-ins*. Antes de publicar, añade CAPTCHA (Turnstile o hCaptcha, gratuitos) para frenar la creación masiva de cuentas.
3. **Google** (opcional):
   - En [Google Cloud Console](https://console.cloud.google.com/) crea dos ID de cliente OAuth:
     - uno de tipo **Web**;
     - uno de tipo **Android**, con el paquete `com.gymapp.android` y el SHA-1 de tu clave de firma (`./gradlew signingReport`).
   - En Supabase, activa el proveedor *Google* y pega el ID y el secreto del cliente **Web**.
   - Añade a `local.properties`: `google.webClientId=TU_ID_WEB.apps.googleusercontent.com`. Sin esa línea, el botón de Google no aparece.

Al cerrar sesión se borran los datos del móvil; lo sincronizado sigue en la cuenta. Si se usó la app sin cuenta y luego se inicia sesión, todo lo local se sube a esa cuenta.

Si cambias el catálogo base (`BaseExerciseLibrary.kt`), regenera el seed con `python3 -I tools/base_exercises/gen_seed.py`. Los tests y la CI fallan si queda desactualizado.

> La app solo usará la **anon key**. La `service_role` key nunca debe estar en el APK ni en el repositorio.

## Catálogo de ejercicios (wger)

```bash
python3 -I tools/wger_import/import_wger.py
```

Genera `supabase/seed_exercises.sql`, que se ejecuta después de `seed.sql`. Los datos de wger tienen licencia **CC-BY-SA**: hay que mantener la atribución en la pantalla "Acerca de". Los patrones de movimiento se asignan con heurísticas y quedan con `review_status = 'pending'` hasta revisarlos.

## Coherencia de las reglas de evidencia

`core/evidence/EvidenceCatalog.kt` y `supabase/seed.sql` deben tener los mismos códigos de regla. `EvidenceCatalogTest` falla si dejan de coincidir.

## Publicar una versión

La app se distribuye fuera de Play Store (PLAN.md, sección 7). Al empujar un tag `vX.Y.Z`, el workflow `.github/workflows/release.yml`:
1. pasa los tests;
2. compila el APK release (R8) y lo firma;
3. comprueba que la firma es la tuya y que la versión coincide con el tag;
4. lo publica en GitHub Releases con su SHA-256;
5. y por último lo registra en la tabla `app_release`, que es lo que consultan las apps instaladas.

### Una sola vez: la clave de firma

```bash
tools/release/create_keystore.sh ~/gymapp-release.jks
```

**Guarda el `.jks` y su contraseña en dos sitios seguros** (gestor de contraseñas y un disco externo). Si se pierden, las apps instaladas no podrán actualizarse nunca más: Android solo acepta actualizaciones firmadas con la misma clave. No lo guardes dentro del repositorio (`*.jks` y `keystore.properties` están en `.gitignore`).

Para firmar en local, crea `keystore.properties` en la raíz (no se sube):
```
storeFile=/home/tu-usuario/gymapp-release.jks
storePassword=…
keyAlias=gymapp
keyPassword=…
```

### Una sola vez: secretos de GitHub

En *Settings ▸ Environments* crea el entorno **`release`** (puedes exigir tu aprobación antes de cada publicación) y añade estos secretos:

| Secreto | Valor |
|---|---|
| `RELEASE_KEYSTORE_BASE64` | `base64 -w0 ~/gymapp-release.jks` |
| `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_PASSWORD` | La contraseña del keystore (en PKCS12 son la misma) |
| `RELEASE_KEY_ALIAS` | `gymapp` |
| `RELEASE_CERT_SHA256` | La huella que imprime `create_keystore.sh` |
| `SUPABASE_URL`, `SUPABASE_ANON_KEY` | Los mismos que en `local.properties` |
| `GOOGLE_WEB_CLIENT_ID` | El mismo que en `local.properties` (opcional) |
| `SUPABASE_SERVICE_ROLE_KEY` | *Project Settings ▸ API ▸ service_role*. Solo la usa el último paso para escribir en `app_release`; **nunca** va en la app |

### Cada versión

```bash
git tag -a v0.1.0 -m "Primera beta cerrada
• Generador de rutinas, sesión en vivo y progreso"
git push origin v0.1.0
```

- El mensaje del tag es el changelog que verá la gente en la app.
- Añade una línea `[obligatoria]` para que las versiones anteriores tengan que actualizar. Solo se exige cuando la app consigue consultar el servidor, así que sin red se sigue pudiendo entrenar.
- El versionCode sale del tag: `1.2.3` → `10203`. Solo se admiten tags `X.Y.Z` sin sufijos, y el commit tiene que estar en `main`.

### Cómo actualiza la app

- **Cuándo comprueba:** al abrirla (como mucho una vez por hora) y con un trabajo diario que avisa con una notificación. También desde *Rutina ▸ Buscar actualizaciones*.
- **Antes de instalar** comprueba el SHA-256 y que el APK sea de GymApp, de la versión anunciada y con la misma firma. Después lo instala con `PackageInstaller`.
- **La primera vez**, Android pide permitir que GymApp instale apps. Si aparece un aviso de Play Protect, hay que elegir «Instalar de todos modos».

**Probar el actualizador en local** (emulador, builds de depuración, que comparten la clave de depuración):
```bash
./gradlew :app:assembleDebug -Pgymapp.versionName=0.2.0        # la versión "nueva": sirve su APK
./gradlew :app:assembleDebug -Pgymapp.versionName=0.1.0 -Pupdater.manifestUrl=http://10.0.2.2:8765/release.json
```
`release.json` lleva las columnas de `app_release` (`version_code`, `version_name`, `min_supported_code`, `apk_url`, `sha256`, `changelog_es`). Sírvelo con `python3 -m http.server 8765`. En depuración se acepta http, pero solo hacia el ordenador (`10.0.2.2`/`localhost`).

