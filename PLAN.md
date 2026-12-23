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
| 29 | **Grupos de entrenamiento**: amigos, gimnasio/club y coach, con roles, código de invitación y feed privado (ver §4.1) |
| 30 | **Comprobantes de entreno**: sesión registrada, datos de sensor (Health Connect) y foto en vivo con marca de agua (ver §4.2) |
| 31 | **Retos de grupo** con nivel mínimo de comprobante y clasificación por constancia |

### 🔵 Fase 3: innovación
| # | Característica |
|---|---|
| 22 | **Corrección de técnica con la cámara** (ML Kit Pose Detection en el dispositivo): conteo de repeticiones, rango de movimiento, alertas de técnica, velocidad básica de la barra |
| 23 | **Ghost Mode**: competir contra tu "yo" de hace 4, 8 o 12 semanas |
| 24 | Gamificación sana: rachas que perdonan los días de descanso planificados, niveles por músculo, logros de constancia |
| 25 | **Comprobantes avanzados**: video corto con repeticiones verificadas por IA, aprobación del coach, check-in en el gimnasio, difuminado de rostros de terceros (ver §4.2) |
| 32 | **Entrenar juntos**: ver en tiempo real quién del grupo está entrenando y reaccionar (Supabase Realtime) |
| 26 | Tarjetas para compartir entrenos como imagen |
| 27 | Coach con IA conversacional (opcional; sección 8.2) |
| 28 | App de Wear OS (ver la limitación de distribución en la sección 7.4) |

### ⚪ Fase 4: sostenibilidad (opcional)
Donaciones · temas cosméticos · modo entrenador avanzado (panel para coaches con muchos clientes).

### 4.1 Grupos de entrenamiento

> **Por qué:** la constancia es el factor que más pesa en los resultados (ACSM 2026), y la retención es el gran problema del sector (§1.1). Entrenar acompañado y rendir cuentas ante otros ataca ambos.
> Ya hay apps de retos con check-in por foto, y los clubes de las apps de running. Nuestra diferencia: **comprobantes con niveles de verificación**, privacidad por defecto y retos que premian la constancia, no el físico.

**Tipos de grupo**
| Tipo | Tamaño | Para qué | Quién ve qué |
|---|---|---|---|
| **Amigos** | 2–20 | Motivarse y rendir cuentas | Resumen de los entrenos compartidos |
| **Gimnasio / club** | hasta 100 | Comunidad de un gimnasio o equipo | Igual, con admins que moderan |
| **Coach** | 1 coach + clientes | Un entrenador sigue a sus alumnos | El coach ve el detalle de las series y puede **aprobar comprobantes** |

**Funciones**
- **Crear y unirse:**
  - Unirse por código, QR o enlace (página en GitHub Pages que abre la app).
  - Grupos privados: no hay buscador público de grupos.
- **Roles:** dueño, admin, coach y miembro. El dueño y los admins expulsan, moderan y configuran.
- **Feed privado del grupo:**
  - Cada publicación es un entreno compartido: duración, ejercicios, volumen, récords y su **sello de comprobante**.
  - Reacciones (💪 🔥 👏 🏆) y comentarios cortos (≤ 280 caracteres).
  - **Nunca** aparecen peso corporal, medidas ni fotos de progreso.
- **Compartir:** por entreno, o automático por grupo (configurable). Por defecto, nada se comparte.
- **Rutinas compartidas:** el coach o un admin publica una rutina y los miembros la copian a su cuenta.
- **Retos semanales o mensuales:**
  - Métricas: sesiones por semana, minutos frente a la meta de la OMS, racha, o % de mejora de volumen respecto a uno mismo (para que sea justo entre niveles).
  - Cada reto puede exigir un **nivel mínimo de comprobante** para que el entreno cuente.
- **Clasificación por constancia** (sesiones cumplidas frente a las planificadas), no por kilos absolutos.
- **Notificaciones:** "Ana completó Upper A", recordatorio del reto, "tu coach aprobó tu entreno". Se envían con FCM (gratis) o, sin Google Play Services, consultando cada cierto tiempo con WorkManager.
- **Moderación:** reportar contenido, bloquear usuarios, expulsar y salir del grupo. El dueño puede borrar cualquier publicación.

### 4.2 Comprobantes de entreno ("prueba de que entrené")

> Se llaman **comprobantes**, para no confundirlos con la **evidencia científica** del botón "¿Por qué?".

**Niveles de verificación** (cada entreno muestra el nivel más alto alcanzado):

| Nivel | Sello | Cómo se obtiene | Fase |
|---|---|---|---|
| 0 | **Anotado** | Registrado a mano después, sin sesión en vivo | 1 |
| 1 | **Registrado** | Sesión en vivo en la app: temporizador, series con hora y duración ≥ 15 min | 1 |
| 2 | **Con sensor** | Health Connect confirma frecuencia cardiaca elevada o actividad durante la sesión | 2 |
| 3 | **Con foto/video** | Foto o video capturado **con la cámara de la app** durante la sesión | 2 (foto) · 3 (video) |
| 4 | **Reps verificadas** | El video se analiza en el dispositivo (ML Kit Pose Detection) y las repeticiones contadas coinciden con las registradas | 3 |

**Sellos extra**, compatibles con cualquier nivel:
- 📍 **En el gimnasio:** el usuario guarda la ubicación de su gym **solo en el móvil**. El check-in se calcula en el dispositivo, y al servidor solo llega "sí/no" (nunca las coordenadas). Es opcional.
- ✅ **Aprobado por coach/admin:** en grupos de tipo coach, o cuando el reto lo exige.

**Captura del comprobante**
1. Durante la sesión o al terminarla: botón **"Añadir comprobante"**.
2. Se abre la cámara de la app (CameraX). **No se puede elegir desde la galería.**
3. Foto, o video de 5–15 s (Fase 3).
4. Se añade una marca de agua con la fecha, la hora y el nombre del entreno.
5. Se eliminan los metadatos EXIF y GPS.
6. **Difuminado de rostros de terceros** (ML Kit Face Detection, gratis en el dispositivo): la app detecta las caras y el usuario elige cuáles quedan visibles.
7. Compresión: foto WebP de 1080 px (~150 KB); video 720p (~3 MB).
8. Subida al bucket privado de Supabase. Al registrar el comprobante, el trigger `compute_proof_level` de la base de datos valida y fija el nivel.

**Antitrampa** (disuasión, no garantía absoluta):
| Medida | Qué evita |
|---|---|
| Solo cámara en vivo, sin galería | Reutilizar fotos antiguas |
| La hora de recepción la pone el **servidor**. La captura debe caer dentro de la sesión (+30 min) y subirse en un máximo de 48 h (tolerancia para gimnasios sin cobertura) | Comprobantes de otro día |
| Hash SHA-256 del archivo; si se repite, se rechaza | Subir el mismo archivo varias veces |
| El nivel lo calcula un trigger de Postgres; el cliente no puede escribirlo, y los comprobantes son inmutables | Que el móvil "declare" un nivel falso |
| Aprobación del coach o admin | El caso en que la confianza importa de verdad |

> **Honestidad:** cualquier dato que se origina en el móvil se puede falsear con suficiente esfuerzo. Por eso los niveles se presentan como "confianza", y la aprobación humana es el nivel más fuerte.

**Retención de archivos** (para encajar en el 1 GB gratuito):
- **Videos:** 7 días.
- **Fotos:** 30 días.
- Después se borran con `pg_cron` y una Edge Function. Quedan la miniatura, el sello y los metadatos de verificación.
- El usuario puede guardar su copia en local.

**Privacidad**
- Un comprobante solo lo ven los grupos con los que se compartió ese entreno. El acceso es por URL firmada de corta duración.
- Borrar el entreno o la cuenta borra los comprobantes y sus archivos.
- Edad mínima de 16 años para usar grupos, y una política de contenido aceptable (nada de desnudos ni de terceros sin consentimiento).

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
  ├─ groups/               → (Fase 2) grupos, feed, retos, moderación
  └─ proof/                → (Fase 2–3) captura y verificación de comprobantes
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
| **Realtime** | Feed de grupo, reacciones y "entrenando ahora" (Fases 2–3) |
| **Storage** | Avatares, miniaturas de ejercicios y el bucket privado `proofs` para comprobantes (con retención). Las fotos de progreso son locales por defecto |
| **Edge Functions** | Resumen semanal, puntuación de retos, endpoint de versión de la app |
| **pg_cron** | Cierre semanal de retos y limpieza |

### 6.2 Esquema (SQL simplificado)

> La fuente de verdad es `supabase/migrations/`. Este bloque es un resumen y puede omitir columnas: `workout.source` (live/manual), `workout_share.summary`, `challenge.created_by`, etc.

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

-- ===== Grupos y comprobantes (Fase 2–3, ver §4.1 y §4.2) =====
create table training_group (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  kind text not null check (kind in ('friends','gym','coach')),
  description text,
  owner_id uuid not null references auth.users on delete cascade,
  invite_code text unique not null default encode(gen_random_bytes(6),'hex'),
  max_members smallint not null default 20 check (max_members between 2 and 100),
  auto_share_default boolean not null default false,
  created_at timestamptz default now(),
  updated_at timestamptz default now()
);

create table group_member (
  group_id uuid references training_group on delete cascade,
  user_id uuid references auth.users on delete cascade,
  role text not null default 'member' check (role in ('owner','admin','coach','member')),
  status text not null default 'active' check (status in ('active','pending','banned')),
  auto_share boolean not null default false,   -- compartir automáticamente mis entrenos aquí
  joined_at timestamptz default now(),
  primary key (group_id, user_id)
);

create table group_routine (            -- rutinas publicadas por coach/admin
  group_id uuid references training_group on delete cascade,
  routine_id uuid references routine on delete cascade,
  shared_by uuid not null references auth.users,
  shared_at timestamptz default now(),
  primary key (group_id, routine_id)
);

create table workout_proof (            -- comprobante de entreno
  id uuid primary key,
  workout_id uuid not null references workout on delete cascade,
  user_id uuid not null references auth.users on delete cascade,
  kind text not null check (kind in ('session','sensor','photo','video','location')),
  level smallint not null check (level between 0 and 4),  -- lo fija la Edge Function
  storage_path text,                    -- bucket privado 'proofs/{user_id}/{workout_id}/{id}'
  thumb_path text,
  sha256 text unique,                   -- antirreutilización
  captured_at timestamptz,              -- hora del dispositivo (informativa)
  received_at timestamptz not null default now(), -- hora del servidor (la que cuenta)
  metadata jsonb,                       -- FC media/máx, reps contadas por IA, at_gym: true/false
  file_expires_at timestamptz,          -- retención: video 7 días, foto 30 días
  updated_at timestamptz default now(),
  deleted_at timestamptz
);

create table workout_share (            -- un entreno publicado en un grupo
  workout_id uuid references workout on delete cascade,
  group_id uuid references training_group on delete cascade,
  user_id uuid not null references auth.users on delete cascade,
  proof_level smallint not null default 0,  -- nivel máximo de sus comprobantes
  coach_approved boolean not null default false,
  shared_at timestamptz default now(),
  primary key (workout_id, group_id)
);

create table proof_review (             -- aprobación por coach/admin
  id uuid primary key default gen_random_uuid(),
  proof_id uuid not null references workout_proof on delete cascade,
  reviewer_id uuid not null references auth.users on delete cascade,
  decision text not null check (decision in ('approved','rejected')),
  comment text check (char_length(comment) <= 280),
  created_at timestamptz default now(),
  unique (proof_id, reviewer_id)
);

create table share_reaction (
  workout_id uuid, group_id uuid,
  user_id uuid references auth.users on delete cascade,
  emoji text not null check (emoji in ('💪','🔥','👏','🏆')),
  primary key (workout_id, group_id, user_id),
  foreign key (workout_id, group_id) references workout_share on delete cascade
);

create table share_comment (
  id uuid primary key default gen_random_uuid(),
  workout_id uuid, group_id uuid,
  user_id uuid not null references auth.users on delete cascade,
  body text not null check (char_length(body) between 1 and 280),
  created_at timestamptz default now(),
  deleted_at timestamptz,
  foreign key (workout_id, group_id) references workout_share on delete cascade
);

create table challenge (
  id uuid primary key default gen_random_uuid(),
  group_id uuid references training_group on delete cascade,
  title text not null,
  metric text not null check (metric in ('sessions','who_minutes','streak','volume_pct')),
  target numeric not null,
  min_proof_level smallint not null default 1,  -- nivel mínimo para que un entreno cuente
  starts_on date not null,
  ends_on date not null
);

create table content_report (
  id uuid primary key default gen_random_uuid(),
  reporter_id uuid not null references auth.users on delete cascade,
  group_id uuid references training_group on delete cascade,
  target_type text not null check (target_type in ('share','comment','proof','user')),
  target_id uuid not null,
  reason text not null,
  status text not null default 'open' check (status in ('open','resolved')),
  created_at timestamptz default now()
);

create table user_block (
  blocker_id uuid references auth.users on delete cascade,
  blocked_id uuid references auth.users on delete cascade,
  primary key (blocker_id, blocked_id)
);
-- La ubicación del gimnasio NO se guarda en el servidor: el check-in se calcula en el móvil.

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
| 1 GB de Storage | Limitado; los comprobantes son lo que más ocupa | Fotos de progreso solo en local. Comprobantes comprimidos (foto ~150 KB, video ~3 MB), retención de 7 días para videos y 30 para fotos, y miniaturas en el feed. Estimación: 50 usuarios activos ≈ 250–300 MB |
| Transferencia de salida (egress) | Cada vez que alguien ve un comprobante consume cuota | El feed carga miniaturas; el archivo completo solo se descarga al tocarlo |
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
3. El APK se descarga en el almacenamiento privado de la app y se **verifica su SHA-256** mientras llega, además del paquete, la versión y la firma, antes de instalarlo. *(Cambio respecto a `DownloadManager`: su carpeta es pública y otra app podría cambiar el archivo entre la comprobación y la instalación.)*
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
- **Grupos y comprobantes:**
  - Compartir es opt-in.
  - Bucket `proofs` privado con URLs firmadas de corta duración. Sus políticas de Storage solo permiten leer a los miembros de los grupos donde se compartió el entreno.
  - Metadatos EXIF y GPS eliminados.
  - Difuminado de rostros de terceros.
  - El check-in en el gimnasio se calcula en el móvil.
  - Edad mínima de 16 años para grupos.
  - Política de contenido aceptable, con herramientas para reportar, bloquear y expulsar.
- Moderación: **no hay detección automática de contenido inapropiado gratuita y fiable**. La moderación es humana (reportes y admins del grupo). Hay que decirlo en la política de contenido.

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
- [x] Revisión de accesibilidad: contraste AA y objetivos táctiles ≥ 48 dp (23-12-2026)
  - `Text3` pasa de `#6B7280` (3,3–4,0:1, no llegaba a AA) a `#818A9B` (≥ 4,5:1 en las tres superficies). Nuevo `BorderStrong` `#636D82` para el borde de los campos de texto (≥ 3:1). `ContrastTest` comprueba todos los pares en cada compilación
  - Botones «−»/«+» de peso y repeticiones de 56 dp, con nombre hablado («Subir peso»)
  - Los chips se anuncian según lo que son: casilla (varios), botón de opción (uno del grupo) o botón (acciones como «Editar» o «Saltar»). Los símbolos tienen descripción («Quitar Sentadilla goblet»)
  - Pendiente: actualizar `Text3` y `BorderStrong` en las variables de Figma
- [ ] Traspaso a Compose: tokens de color y tipografía → `core:designsystem`

### Fase 0: preparación (1–2 semanas)
- [x] Repo Git local + README *(pendiente: crear el repo en GitHub y elegir licencia)*
- [x] Proyecto Android multi-módulo + version catalog (AGP 9.0.1, Kotlin 2.3, Compose BOM 2026.09.00) *(los convention plugins se añaden cuando haya más módulos Android, en la Fase 1)*
- [x] Design system en Compose: tokens de Figma, tipografía, formas, `GymButton`, `GymChip`, `EvidenceBadge` *(pendiente: empaquetar la fuente Inter)*
- [x] Migraciones de Supabase: esquema completo, RLS, triggers, perfil automático *(pendiente: crear el proyecto y aplicarlas)*
- [x] Script de importación de wger → `supabase/seed_exercises.sql` *(pendiente: ejecutarlo y revisar las traducciones)*
- [x] `evidence_rule` sembrada (19 reglas), con un test que la sincroniza con `EvidenceCatalog.kt`
- [x] Núcleo del motor: `SplitSelector`, `VolumeTargets`, `FractionalVolume` + tests
- [x] CI en GitHub Actions: tests, APK debug, comprobación del importador *(detekt/ktlint en la Fase 1)*
- [x] Primera compilación verificada (21-12-2026): APK debug sin errores y 86 tests en verde (motor 55, datos 26, evidencia 5). Se subió AGP 9.0.1 → 9.1.1, Gradle 9.1.0 → 9.3.1 y compileSdk 36 → 37, que exige el BOM de Compose 2026.09.00; targetSdk sigue en 36
- [x] Primera prueba en emulador (API 37, sin Supabase): onboarding, cuestionario de salud, rutina generada, sesión en vivo con descanso y notificación, progreso, medidas y «¿Por qué?» funcionan sin cierres. Corregido: casillas pulsables en toda la fila, iconos de la barra de estado invisibles, reps que no se arrastraban entre series y aviso de descanso que llegaba ~1,5 min tarde por no declarar SCHEDULE_EXACT_ALARM
- [ ] Probar en un móvil real y con Supabase (login con Google, sincronización)

### Fase 1: MVP (8–10 semanas)
- [x] Room + repositorios + sincronización con outbox *(compila; sin probar en un dispositivo)*
  - Módulo `core:data`: Room (rutinas, días, ejercicios, entrenos, series), outbox transaccional y cursores de descarga
  - Motor de sincronización: subida por orden de dependencias, descarga paginada por `(updated_at, id)`, los cambios locales sin subir no se sobrescriben
  - WorkManager: sincroniza 10 s después de cada cambio (con reintentos) y cada 6 h
  - Catálogo base con UUID estables y `supabase/seed_base_exercises.sql` generado
  - Botón «Guardar como mi rutina» en la pantalla del generador
  - Pendiente: la sincronización arranca cuando haya sesión (siguiente punto: Auth)
- [x] Auth (email, Google, anónimo) con supabase-kt *(compila; sin probar en un dispositivo)*
  - Correo y contraseña con confirmación, Google con Credential Manager y nonce, invitado convertible en cuenta permanente, y modo «solo en este móvil»
  - Al iniciar sesión, lo creado antes se sube a la cuenta; al cerrar sesión se borran los datos locales (con aviso de cambios sin subir)
  - Pendiente: recuperar contraseña (necesita enlace profundo a la app) y CAPTCHA para invitados antes de publicar
- [x] Onboarding con PAR-Q+ y cuestionario *(compila; sin probar en un dispositivo)*
  - Aviso médico, año de nacimiento (mínimo 16 años, aviso para menores), cribado de 7 preguntas basado en el PAR-Q+, resultado con su fuente y cuestionario de objetivos que genera y guarda la primera rutina
  - Del cribado solo se guardan el resultado y la fecha, no las respuestas; se repite cada 12 meses o a petición
  - Perfil en Room sincronizado con `public.profile`; en un móvil nuevo se espera a bajarlo antes de repetir el onboarding
  - Nueva regla de evidencia `SCREENING_PARQ` (PAR-Q+ Collaboration; ACSM, Riebe et al. 2015)
  - Pendiente antes de publicar: sustituir la redacción propia por la versión oficial en español del PAR-Q+ con permiso de sus autores
- [x] **`core:engine`: generador de rutinas + tests exhaustivos** *(compilado; 55 tests en verde)*
  - Catálogo base offline de 74 ejercicios con equipo, zonas que cargan y exigencia técnica
  - Selección por huecos y patrones, volumen fraccional con techo de 20, prescripción por objetivo, ajuste al tiempo, mayores de 65 y PAR-Q+
  - Tests sobre las 2.500 combinaciones del cuestionario
  - Pantalla provisional del cuestionario con la rutina en vivo y las fuentes
- [x] Biblioteca de ejercicios, rutinas manuales y plantillas *(compila; sin probar en un dispositivo)*
  - Biblioteca: búsqueda sin tildes por nombre, músculo o equipo; filtro por músculo y por el equipo del perfil; los contraindicados por tus lesiones se ocultan (o se muestran marcados con ⚠)
  - Editor de la rutina activa: renombrar, añadir y quitar días, añadir ejercicios con la prescripción del motor, editar series/reps/RIR/descanso (con avisos si baja de 60 s o va al fallo), reordenar, quitar y sustituir
  - Sustitutos («máquina ocupada»): mismo patrón de movimiento (o mismo músculo en aislamiento), compatibles con equipo y lesiones, priorizando el mismo tipo de carga
  - 7 plantillas con su regla de evidencia; pasan por el generador, así respetan lesiones, edad y PAR-Q+, y se pueden editar
  - Rutinas creadas desde cero; lista de rutinas guardadas para cambiar la activa o borrarlas (borrado lógico, el historial se conserva)
- [x] Sesión en vivo: registro en 1 toque, temporizador, RIR *(compila; sin probar en un dispositivo)*
  - Pestañas «Entrenar» y «Rutina»; «Entrenar» marca el día que toca, reanuda el entreno en curso (máx. 12 h) y muestra el historial reciente
  - Cada serie viene rellenada con la sesión anterior; doble progresión (`PROGRESSION_2_10`): al completar el tope del rango en todas las series sin bajar del RIR objetivo, +2,5 % tren superior / +5 % inferior, redondeado al incremento del equipo
  - Descanso con cuenta atrás, +15 s y saltar; vibra en pantalla y avisa con notificación en segundo plano (`AlarmManager`)
  - Deshacer la última serie, descartar un entreno vacío, resumen al terminar; peso en kg en la base de datos y kg/lb en pantalla
- [x] Historial, gráficas, récords, volumen por músculo frente al objetivo *(compila; sin probar en un dispositivo)*
  - Pestaña «Progreso»: sesiones de la semana frente al mínimo de la OMS y racha de semanas cumpliéndolo
  - Series efectivas por músculo (esta semana o la anterior) frente al objetivo de la rutina, con el recuento fraccional del generador
  - Récords por ejercicio: 1RM estimado (Epley, solo hasta 10 repeticiones; nueva regla `E1RM_ESTIMATE`) o mejor serie en ejercicios sin carga
  - Gráfica de evolución por ejercicio e historial con el detalle de cada entreno; los récords nuevos aparecen en el resumen al terminar
- [x] Medidas corporales, importación/exportación CSV *(compila; sin probar en un dispositivo)*
  - Medidas (peso, % grasa, cintura, cadera, pecho, brazo, muslo) con gráfica por medida y validación de errores de tecleo
  - **Solo en el móvil por defecto**; sincronizarlas con la cuenta es opcional y desactivarlo borra la copia del servidor (si no hay red, queda pendiente para la siguiente sincronización)
  - Exportación CSV de entrenos y de medidas con el selector de archivos del sistema; celdas protegidas contra fórmulas
  - Importación de entrenos desde Strong, Hevy y el CSV propio, con resumen previo (ejercicios sin equivalencia, filas omitidas, libras en Strong); ids estables, así que reimportar no duplica
  - Pendiente: exportación JSON completa y fotos de progreso (solo locales)
- [x] Pantalla "¿Por qué?" con las citas *(compila; sin probar en un dispositivo)*
  - Botón «¿Por qué?» reutilizable: hoja con cada regla, su nivel de evidencia explicado en llano, la cita y el enlace a la fuente
  - Presente en cada ejercicio de la rutina generada, el volumen semanal, las notas, el editor, la sesión en vivo (prescripción, progresión y descanso), las plantillas, el cuestionario de salud y «Progreso»
  - Pantalla «¿En qué se basa GymApp?» con todas las reglas agrupadas por nivel de evidencia
- [x] Actualizador integrado + pipeline de releases (21-12-2026)
  - `core:updater`: consulta `app_release`, diálogo con changelog («Más tarde» respeta 24 h; obligatoria si la versión es menor que `min_supported_code`), descarga privada con SHA-256, comprobación de paquete, versión y firma, e instalación con `PackageInstaller`. Además, aviso diario por notificación y «Buscar actualizaciones» en Rutina
  - Probado en emulador de punta a punta: de 0.1.0 a 0.2.0 con permiso de instalación y confirmación de Android. 8 tests (política y descarga) y 2 del lector de `app_release`
  - `release.yml`: tag anotado `vX.Y.Z` en `main` → tests → APK release firmado → firma y versión verificadas → GitHub Release con SHA-256 → fila en `app_release`. Versión derivada del tag (`1.2.3` → `10203`)
  - APK release con R8 compilado y probado en emulador: 3,2 MB, firmas v2 y v3
  - **Te toca a ti:** crear la clave (`tools/release/create_keystore.sh`) con su copia de seguridad, crear el repo en GitHub y añadir los secretos (README, «Publicar una versión»)
- [x] Privacidad y cuenta antes de la beta (§9) (21-12-2026)
  - Borrar la cuenta: Edge Function `delete-account`. Valida la sesión, exige la confirmación «BORRAR», borra los archivos de Storage y después el usuario, con borrado en cascada. 4 tests en Deno. Sin cuenta: «Borrar los datos de este móvil»
  - «Todos mis datos (JSON)» en *Progreso ▸ Exportar / importar*: todas las tablas sin `user_id` ni filas borradas, con los nombres de los ejercicios
  - Política de privacidad y términos en `docs/legal`, empaquetados en la app y legibles sin red. **Borrador: revisa el texto y rellena los `[corchetes]`** (responsable, contacto, región de Supabase, fecha)
  - Pantalla «Acerca de y privacidad» en Rutina: versión, aviso de salud, documentos, borrado y créditos
  - Pendiente: crédito de wger (CC BY-SA) cuando su catálogo entre en la app; hoy solo se usa el catálogo propio
- [ ] **Beta cerrada** (cuenta de distribución limitada, ≤ 20 testers)

### Fase 2: diferenciación + grupos (9–11 semanas)
- [x] Progresión automática y detección de estancamiento (23-12-2026)
  - La doble progresión ya existía (Fase 1). Nuevo `PlateauDetector`: 3 sesiones seguidas sin mejorar la mejor serie (Epley, sin tope de repeticiones; las mejoras < 1 % no cuentan) = estancado; 2 sesiones un 5 % por debajo del mejor valor = retroceso. Solo cuentan las últimas 8 semanas
  - Un ejercicio estancado: aviso en la sesión en vivo (bajar un 10 % o cambiar de variante). Dos o más, y al menos un tercio de los ejercicios con datos: «Empezar una semana de descarga» en Progreso
  - Descarga de 7 días: la mitad de series, −10 % de carga redondeado al incremento del equipo y RIR + 2. Se guarda solo en el móvil y se borra con los datos. «Ahora no» pospone el aviso 14 días, y tras una descarga no vuelve a salir en 21
  - Regla `DELOAD_4_8` (evidencia baja) con fuentes reales: Bell et al. 2023 (consenso Delphi) y Coleman et al. 2024 (ensayo aleatorizado: una semana de descarga no cambia la hipertrofia y frena un poco la fuerza de piernas)
- [x] Health Connect + Readiness Score (23-12-2026)
  - Opcional y solo lectura (`connect-client` 1.1.0): sueño de anoche, VFC (RMSSD) y pulso en reposo de las últimas 4 semanas. Los datos crudos no se guardan; solo la puntuación del día en `workout.readiness_score`
  - Puntuación de 0 a 100. Pesos: sueño 50, VFC 30, pulso 20; si falta alguno, se reparte entre los que hay. El sueño puntúa 100 con 7 h o más y 10 con 4 h o menos. La VFC (en logaritmo) y el pulso se comparan con tu media de al menos 7 días
  - Por debajo de 60 puntos: −20 % de series; por debajo de 40: −30 %. La carga no cambia y siempre se puede «Entrenar normal». En una semana de descarga no se quita más
  - Reglas nuevas: `READINESS_SLEEP` (moderada; Craven et al. 2022: una mala noche quita ~3 % de fuerza) y `READINESS_HRV` (baja: no hay metaanálisis en fuerza)
  - Pantalla de motivo para Health Connect (abre la política de privacidad, que ahora tiene una sección de Health Connect con el uso limitado). Conectar y desconectar desde *Acerca de y privacidad*. La versión de depuración trae un botón de datos de prueba
  - Pendiente: los pasos diarios (PLAN §4) no se usan; la evidencia para ajustar la fuerza con ellos es aún más débil
- [x] Mapa de calor muscular (23-12-2026)
  - En Progreso: figura de frente y de espaldas con 11 grupos musculares, coloreados por series efectivas de la semana (indirectas = 0,5) frente al objetivo de la rutina: sin series, por debajo del mínimo, en camino y objetivo cumplido. Sin rutina generada, el objetivo es 10 series
  - Al tocar un músculo: series, sesiones de la semana y días desde la última vez. Aviso si un grupo grande se entrenó solo 1 vez (FREQ_2X)
  - Sin «% de recuperación»: no hay evidencia sólida para ponerle un número. Para TalkBack, el mapa se describe entero en texto
- [ ] Registro por voz, widgets
- [ ] Nutrición ligera + escáner
- [ ] Cardio frente a la meta de la OMS; perfiles de equipamiento y "máquina ocupada"
- [ ] **Grupos**: crear y unirse (código, QR, enlace), roles, feed privado, reacciones, comentarios, moderación
- [ ] **Comprobantes nivel 0–3 (foto)**: sello de sesión, sensor de Health Connect, foto en vivo con marca de agua, EXIF eliminado
- [x] Esquema, triggers (`compute_proof_level`, `refresh_share_proof_level`, `apply_proof_review`), RLS, RPC (`join_group`, `set_member_role`, `ban_member`, `group_member_profiles`) y bucket `proofs` → ya en `supabase/migrations/` *(sin aplicar todavía)*
- [ ] Retención automática (`pg_cron` + Edge Function `proof-cleanup`)
- [ ] Retos de grupo con nivel mínimo de comprobante; clasificación por constancia
- [ ] Notificaciones (FCM o WorkManager)
- [ ] Diseño en Figma: pantallas "Grupo / feed" y "Añadir comprobante"

### Fase 3: innovación (8–12 semanas)
- [ ] Corrección de técnica con la cámara (empezando por sentadilla, press de banca y peso muerto)
- [ ] **Comprobante en video + nivel 4 "Reps verificadas"** (reutiliza el conteo de repeticiones del form check)
- [ ] Aprobación de comprobantes por coach/admin; grupos de tipo coach con rutinas compartidas
- [ ] Check-in "En el gimnasio" (geocerca calculada en el móvil)
- [ ] Difuminado de rostros de terceros (ML Kit Face Detection)
- [ ] "Entrenando ahora" en tiempo real (Realtime)
- [ ] Ghost Mode
- [ ] Gamificación y logros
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
| Retención D30 de usuarios en un grupo frente a los que no están en ninguno | ≥ +10 puntos |
| Entrenos compartidos con comprobante de nivel ≥ 1 (Registrado) | > 80 % |
| Reportes de contenido resueltos en < 48 h | > 90 % |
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
