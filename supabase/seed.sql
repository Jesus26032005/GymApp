-- GymApp · Datos semilla del catálogo (se ejecuta con `supabase db reset`).
-- Los ejercicios se generan aparte con tools/wger_import → supabase/seed_exercises.sql

insert into public.muscle (code, name_es, name_en, body_region, is_major) values
  ('chest','Pecho','Chest','upper',true),
  ('back','Espalda','Back','upper',true),
  ('shoulders','Hombros','Shoulders','upper',true),
  ('biceps','Bíceps','Biceps','upper',false),
  ('triceps','Tríceps','Triceps','upper',false),
  ('forearms','Antebrazos','Forearms','upper',false),
  ('quads','Cuádriceps','Quadriceps','lower',true),
  ('hamstrings','Isquiotibiales','Hamstrings','lower',true),
  ('glutes','Glúteos','Glutes','lower',true),
  ('calves','Gemelos','Calves','lower',false),
  ('abs','Abdomen','Abs','core',false)
on conflict (code) do update set name_es = excluded.name_es, name_en = excluded.name_en,
  body_region = excluded.body_region, is_major = excluded.is_major;

insert into public.equipment (code, name_es) values
  ('barbell','Barra'), ('dumbbell','Mancuernas'), ('kettlebell','Kettlebell'), ('machine','Máquina'),
  ('cable','Polea'), ('bands','Bandas'), ('bench','Banco'), ('pull_up_bar','Barra de dominadas'),
  ('bodyweight','Peso corporal')
on conflict (code) do update set name_es = excluded.name_es;

-- Debe coincidir con core/evidence/EvidenceCatalog.kt (lo comprueba EvidenceCatalogTest).
insert into public.evidence_rule (code, statement_es, evidence_level, citation, url) values
  ('HEALTH_MIN_2D', 'Fuerza al menos 2 días por semana con los grandes grupos musculares.', 'high', 'OMS 2020 — Directrices sobre actividad física y comportamiento sedentario', 'https://www.ncbi.nlm.nih.gov/books/NBK566048/'),
  ('CARDIO_150', '150–300 min/semana de actividad aeróbica moderada o 75–150 min vigorosa.', 'high', 'OMS 2020 — Directrices sobre actividad física y comportamiento sedentario', 'https://www.ncbi.nlm.nih.gov/books/NBK566048/'),
  ('OLDER_BALANCE', 'Mayores de 65: añadir equilibrio y fuerza funcional 3 o más días por semana.', 'high', 'OMS 2020 — Directrices sobre actividad física y comportamiento sedentario', 'https://www.ncbi.nlm.nih.gov/books/NBK566048/'),
  ('FREQ_2X', 'Entrenar cada grupo muscular mayor al menos 2 veces por semana.', 'high', 'ACSM Position Stand 2026', 'https://acsm.org/resistance-training-guidelines-update-2026/'),
  ('VOL_START_10', 'Empezar con ~10 series semanales por músculo; más volumen produce más hipertrofia (dosis-respuesta).', 'high', 'ACSM Position Stand 2026; Schoenfeld et al. 2017', 'https://pubmed.ncbi.nlm.nih.gov/27433992/'),
  ('VOL_ADV_12_20', 'Avanzados: 12–20 series semanales por músculo, con rendimientos decrecientes por encima.', 'moderate', 'Revisión de hard sets (PMC8884877); Pelland et al. 2024', 'https://pmc.ncbi.nlm.nih.gov/articles/PMC8884877'),
  ('VOL_FRACTIONAL', 'Las series indirectas cuentan como 0,5 para el músculo secundario.', 'moderate', 'Pelland et al. 2024 (preprint)', 'https://sportrxiv.org/index.php/server/preprint/view/460'),
  ('LOAD_STRENGTH', 'Para fuerza: cargas ≥ ~80 % 1RM, 2–3 series por ejercicio, 1–6 repeticiones.', 'high', 'ACSM Position Stand 2026', 'https://acsm.org/resistance-training-guidelines-update-2026/'),
  ('LOAD_HYPERTROPHY', 'La hipertrofia es similar entre ~30–85 % 1RM si se entrena cerca del fallo; por defecto 6–15 repeticiones.', 'high', 'ACSM Position Stand 2026; Schoenfeld et al. 2017', 'https://acsm.org/resistance-training-guidelines-update-2026/'),
  ('POWER_VELOCITY', 'Para potencia: 30–70 % 1RM levantando a máxima velocidad.', 'moderate', 'ACSM Position Stand 2026', 'https://acsm.org/resistance-training-guidelines-update-2026/'),
  ('RIR_NOT_FAILURE', 'No es necesario llegar al fallo; dejar 1–3 repeticiones en reserva (RIR).', 'moderate', 'ACSM Position Stand 2026', 'https://acsm.org/resistance-training-guidelines-update-2026/'),
  ('REST_60_90', 'Descansar más de 60 s aporta un pequeño beneficio; sin diferencia clara por encima de 90 s.', 'moderate', 'Singer et al. 2024', 'https://pubmed.ncbi.nlm.nih.gov/39205815/'),
  ('MACHINES_EQUAL', 'Máquinas y peso libre producen resultados similares en el adulto promedio.', 'moderate', 'ACSM Position Stand 2026', 'https://acsm.org/resistance-training-guidelines-update-2026/'),
  ('PERIODIZATION_SIMPLE', 'La periodización compleja no mejora de forma consistente los resultados; prima la constancia.', 'moderate', 'ACSM Position Stand 2026', 'https://acsm.org/resistance-training-guidelines-update-2026/'),
  ('PROGRESSION_2_10', 'Aumentar la carga ~2–10 % al completar el rango de repeticiones (doble progresión).', 'moderate', 'ACSM 2009; NSCA Essentials of Strength Training and Conditioning', null),
  ('DELOAD_4_8', 'Ante estancamiento o fatiga, una semana de descarga (menos series y algo menos de carga) ayuda a recuperarse; cada 4–8 semanas es lo habitual. No mejora la hipertrofia y puede frenar un poco la fuerza.', 'low', 'Bell et al. 2023, consenso Delphi (Sports Med Open, 2023); Coleman et al. 2024, ensayo aleatorizado (PeerJ 12:e16777)', 'https://pmc.ncbi.nlm.nih.gov/articles/PMC10511399/'),
  ('BEGINNER_SIMPLE', 'Lo más importante es pasar de no entrenar a entrenar: programas simples de cuerpo completo.', 'high', 'ACSM Position Stand 2026', 'https://acsm.org/resistance-training-guidelines-update-2026/'),
  ('SCREENING_PARQ', 'Antes de empezar, un cribado tipo PAR-Q+: si hay alguna respuesta positiva, consultar a un profesional de la salud y empezar con intensidad baja.', 'moderate', 'PAR-Q+ Collaboration (Warburton et al. 2011); Riebe et al. 2015, ACSM Preparticipation Screening (Med Sci Sports Exerc 47:2473)', 'https://eparmedx.com/'),
  ('E1RM_ESTIMATE', 'El 1RM estimado con fórmulas como la de Epley es una aproximación útil hasta ~10 repeticiones; con más, pierde precisión.', 'moderate', 'Epley 1985; LeSuer et al. 1997, J Strength Cond Res 11(4):211–213', null),
  ('READINESS_SLEEP', 'Dormir poco empeora el rendimiento: poco en fuerza máxima (~3 % tras una mala noche) y más en series largas. Los adultos deberían dormir 7 h o más.', 'moderate', 'Craven et al. 2022, metaanálisis de 69 estudios (Sports Med, 2022); Watson et al. 2015, consenso AASM/SRS', 'https://pmc.ncbi.nlm.nih.gov/articles/PMC9584849/'),
  ('READINESS_HRV', 'Una VFC por debajo de tu rango habitual o un pulso en reposo más alto pueden indicar fatiga; usarlos para ajustar el entrenamiento de fuerza tiene evidencia limitada.', 'low', 'Revisión narrativa sobre VFC en fuerza y acondicionamiento, 2024', 'https://pmc.ncbi.nlm.nih.gov/articles/PMC11204851/')
on conflict (code) do update set statement_es = excluded.statement_es, evidence_level = excluded.evidence_level,
  citation = excluded.citation, url = excluded.url;

insert into public.achievement (code, name_es, description_es) values
  ('FIRST_WORKOUT', 'Primer entreno', 'Completaste tu primera sesión.'),
  ('WHO_WEEK', 'Semana OMS', 'Cumpliste el mínimo de 2 sesiones de fuerza en una semana.'),
  ('STREAK_4W', 'Constancia', '4 semanas seguidas cumpliendo tu plan.'),
  ('FIRST_PR', 'Primer récord', 'Superaste tu mejor marca en un ejercicio.')
on conflict (code) do update set name_es = excluded.name_es, description_es = excluded.description_es;
