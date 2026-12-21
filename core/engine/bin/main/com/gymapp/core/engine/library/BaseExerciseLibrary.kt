package com.gymapp.core.engine.library

import com.gymapp.core.model.BodyArea
import com.gymapp.core.model.BodyArea.ANKLE
import com.gymapp.core.model.BodyArea.ELBOW
import com.gymapp.core.model.BodyArea.HIP
import com.gymapp.core.model.BodyArea.KNEE
import com.gymapp.core.model.BodyArea.LOWER_BACK
import com.gymapp.core.model.BodyArea.SHOULDER
import com.gymapp.core.model.BodyArea.WRIST
import com.gymapp.core.model.Equipment
import com.gymapp.core.model.Equipment.BANDS
import com.gymapp.core.model.Equipment.BARBELL
import com.gymapp.core.model.Equipment.BENCH
import com.gymapp.core.model.Equipment.BODYWEIGHT
import com.gymapp.core.model.Equipment.CABLE
import com.gymapp.core.model.Equipment.DUMBBELL
import com.gymapp.core.model.Equipment.KETTLEBELL
import com.gymapp.core.model.Equipment.MACHINE
import com.gymapp.core.model.Equipment.PULL_UP_BAR
import com.gymapp.core.model.Exercise
import com.gymapp.core.model.Mechanic
import com.gymapp.core.model.Mechanic.COMPOUND
import com.gymapp.core.model.Mechanic.ISOLATION
import com.gymapp.core.model.MovementPattern
import com.gymapp.core.model.MovementPattern.CORE
import com.gymapp.core.model.MovementPattern.HINGE
import com.gymapp.core.model.MovementPattern.HORIZONTAL_PULL
import com.gymapp.core.model.MovementPattern.HORIZONTAL_PUSH
import com.gymapp.core.model.MovementPattern.LUNGE
import com.gymapp.core.model.MovementPattern.SQUAT
import com.gymapp.core.model.MovementPattern.VERTICAL_PULL
import com.gymapp.core.model.MovementPattern.VERTICAL_PUSH
import com.gymapp.core.model.MuscleGroup
import com.gymapp.core.model.MuscleGroup.ABS
import com.gymapp.core.model.MuscleGroup.BACK
import com.gymapp.core.model.MuscleGroup.BICEPS
import com.gymapp.core.model.MuscleGroup.CALVES
import com.gymapp.core.model.MuscleGroup.CHEST
import com.gymapp.core.model.MuscleGroup.GLUTES
import com.gymapp.core.model.MuscleGroup.HAMSTRINGS
import com.gymapp.core.model.MuscleGroup.QUADS
import com.gymapp.core.model.MuscleGroup.SHOULDERS
import com.gymapp.core.model.MuscleGroup.TRICEPS
import java.util.UUID

/**
 * Catálogo base, curado a mano, que viaja dentro del APK para que el generador funcione
 * sin conexión y sin depender de la importación de wger. Cada ejercicio declara el equipo
 * que necesita (todo a la vez), las zonas que carga (modo lesión) y su exigencia técnica.
 *
 * Las ids llevan el prefijo "base:"; al sincronizar se enlazarán con el catálogo de wger.
 */
object BaseExerciseLibrary {

    private fun ex(
        id: String,
        name: String,
        pattern: MovementPattern,
        mechanic: Mechanic,
        primary: Set<MuscleGroup>,
        secondary: Set<MuscleGroup> = emptySet(),
        equipment: Set<Equipment>,
        contra: Set<BodyArea> = emptySet(),
        skill: Int = 1,
        timed: Boolean = false,
    ) = Exercise("base:$id", name, pattern, mechanic, primary, secondary, equipment, contra, skill, timed)

    private val ISO = MovementPattern.ISOLATION

    val all: List<Exercise> = listOf(
        // ---- Sentadilla ----
        ex("back_squat", "Sentadilla trasera con barra", SQUAT, COMPOUND, setOf(QUADS), setOf(GLUTES), setOf(BARBELL), setOf(KNEE, LOWER_BACK), 3),
        ex("goblet_squat", "Sentadilla goblet", SQUAT, COMPOUND, setOf(QUADS), setOf(GLUTES), setOf(DUMBBELL), setOf(KNEE)),
        ex("kb_goblet_squat", "Sentadilla goblet con kettlebell", SQUAT, COMPOUND, setOf(QUADS), setOf(GLUTES), setOf(KETTLEBELL), setOf(KNEE)),
        ex("leg_press", "Prensa de piernas", SQUAT, COMPOUND, setOf(QUADS), setOf(GLUTES), setOf(MACHINE), setOf(KNEE)),
        ex("bw_squat", "Sentadilla con peso corporal", SQUAT, COMPOUND, setOf(QUADS), setOf(GLUTES), setOf(BODYWEIGHT), setOf(KNEE)),
        ex("band_squat", "Sentadilla con banda", SQUAT, COMPOUND, setOf(QUADS), setOf(GLUTES), setOf(BANDS), setOf(KNEE)),
        // ---- Zancada / unilateral ----
        ex("db_split_squat", "Sentadilla búlgara con mancuernas", LUNGE, COMPOUND, setOf(QUADS, GLUTES), setOf(HAMSTRINGS), setOf(DUMBBELL, BENCH), setOf(KNEE), 2),
        ex("db_reverse_lunge", "Zancada atrás con mancuernas", LUNGE, COMPOUND, setOf(QUADS, GLUTES), setOf(HAMSTRINGS), setOf(DUMBBELL), setOf(KNEE)),
        ex("bw_split_squat", "Sentadilla búlgara (pie trasero en una silla)", LUNGE, COMPOUND, setOf(QUADS, GLUTES), setOf(HAMSTRINGS), setOf(BODYWEIGHT), setOf(KNEE), 2),
        ex("reverse_lunge", "Zancada atrás", LUNGE, COMPOUND, setOf(QUADS, GLUTES), setOf(HAMSTRINGS), setOf(BODYWEIGHT), setOf(KNEE)),
        ex("db_step_up", "Subida al banco con mancuernas", LUNGE, COMPOUND, setOf(QUADS, GLUTES), emptySet(), setOf(DUMBBELL, BENCH), setOf(KNEE)),
        // ---- Bisagra de cadera ----
        ex("deadlift", "Peso muerto convencional", HINGE, COMPOUND, setOf(HAMSTRINGS, GLUTES), setOf(BACK, QUADS), setOf(BARBELL), setOf(LOWER_BACK), 3),
        ex("rdl", "Peso muerto rumano con barra", HINGE, COMPOUND, setOf(HAMSTRINGS), setOf(GLUTES, BACK), setOf(BARBELL), setOf(LOWER_BACK), 2),
        ex("db_rdl", "Peso muerto rumano con mancuernas", HINGE, COMPOUND, setOf(HAMSTRINGS), setOf(GLUTES), setOf(DUMBBELL), setOf(LOWER_BACK)),
        ex("kb_swing", "Swing con kettlebell", HINGE, COMPOUND, setOf(GLUTES, HAMSTRINGS), emptySet(), setOf(KETTLEBELL), setOf(LOWER_BACK), 2),
        ex("hip_thrust", "Hip thrust con barra", HINGE, COMPOUND, setOf(GLUTES), setOf(HAMSTRINGS), setOf(BARBELL, BENCH), setOf(HIP), 2),
        ex("glute_bridge", "Puente de glúteo", HINGE, COMPOUND, setOf(GLUTES), setOf(HAMSTRINGS), setOf(BODYWEIGHT)),
        ex("sl_rdl", "Peso muerto a una pierna", HINGE, COMPOUND, setOf(HAMSTRINGS), setOf(GLUTES), setOf(BODYWEIGHT), setOf(ANKLE), 2),
        ex("band_good_morning", "Buenos días con banda", HINGE, COMPOUND, setOf(HAMSTRINGS), setOf(GLUTES), setOf(BANDS), setOf(LOWER_BACK)),
        ex("db_sl_rdl", "Peso muerto rumano a una pierna con mancuerna", HINGE, COMPOUND, setOf(HAMSTRINGS), setOf(GLUTES), setOf(DUMBBELL), setOf(LOWER_BACK, ANKLE), 2),
        ex("sl_hip_thrust", "Hip thrust a una pierna", HINGE, COMPOUND, setOf(GLUTES), setOf(HAMSTRINGS), setOf(BODYWEIGHT), setOf(HIP)),
        ex("band_leg_curl", "Curl femoral con banda", ISO, ISOLATION, setOf(HAMSTRINGS), equipment = setOf(BANDS)),
        ex("nordic_curl", "Curl nórdico", ISO, ISOLATION, setOf(HAMSTRINGS), equipment = setOf(BODYWEIGHT), contra = setOf(KNEE), skill = 3),
        ex("leg_curl", "Curl femoral en máquina", ISO, ISOLATION, setOf(HAMSTRINGS), equipment = setOf(MACHINE)),
        ex("leg_extension", "Extensión de cuádriceps", ISO, ISOLATION, setOf(QUADS), equipment = setOf(MACHINE), contra = setOf(KNEE)),
        // ---- Empuje horizontal ----
        ex("bench_press", "Press de banca con barra", HORIZONTAL_PUSH, COMPOUND, setOf(CHEST), setOf(TRICEPS, SHOULDERS), setOf(BARBELL, BENCH), setOf(SHOULDER), 2),
        ex("db_bench_press", "Press de banca con mancuernas", HORIZONTAL_PUSH, COMPOUND, setOf(CHEST), setOf(TRICEPS, SHOULDERS), setOf(DUMBBELL, BENCH), setOf(SHOULDER)),
        ex("incline_db_press", "Press inclinado con mancuernas", HORIZONTAL_PUSH, COMPOUND, setOf(CHEST), setOf(SHOULDERS, TRICEPS), setOf(DUMBBELL, BENCH), setOf(SHOULDER)),
        ex("db_floor_press", "Press de suelo con mancuernas", HORIZONTAL_PUSH, COMPOUND, setOf(CHEST), setOf(TRICEPS), setOf(DUMBBELL), setOf(SHOULDER)),
        ex("machine_chest_press", "Press de pecho en máquina", HORIZONTAL_PUSH, COMPOUND, setOf(CHEST), setOf(TRICEPS, SHOULDERS), setOf(MACHINE), setOf(SHOULDER)),
        ex("push_up", "Flexiones", HORIZONTAL_PUSH, COMPOUND, setOf(CHEST), setOf(TRICEPS, SHOULDERS), setOf(BODYWEIGHT), setOf(SHOULDER, WRIST)),
        ex("band_chest_press", "Press de pecho con banda", HORIZONTAL_PUSH, COMPOUND, setOf(CHEST), setOf(TRICEPS), setOf(BANDS), setOf(SHOULDER)),
        ex("incline_push_up", "Flexiones inclinadas (manos elevadas)", HORIZONTAL_PUSH, COMPOUND, setOf(CHEST), setOf(TRICEPS, SHOULDERS), setOf(BODYWEIGHT), setOf(SHOULDER, WRIST)),
        ex("decline_push_up", "Flexiones con pies elevados", HORIZONTAL_PUSH, COMPOUND, setOf(CHEST), setOf(SHOULDERS, TRICEPS), setOf(BODYWEIGHT), setOf(SHOULDER, WRIST), 2),
        ex("db_floor_fly", "Aperturas en el suelo con mancuernas", ISO, ISOLATION, setOf(CHEST), equipment = setOf(DUMBBELL), contra = setOf(SHOULDER)),
        ex("band_fly", "Aperturas con banda", ISO, ISOLATION, setOf(CHEST), equipment = setOf(BANDS), contra = setOf(SHOULDER)),
        ex("cable_fly", "Aperturas en polea", ISO, ISOLATION, setOf(CHEST), equipment = setOf(CABLE), contra = setOf(SHOULDER)),
        // ---- Empuje vertical ----
        ex("ohp", "Press militar con barra", VERTICAL_PUSH, COMPOUND, setOf(SHOULDERS), setOf(TRICEPS), setOf(BARBELL), setOf(SHOULDER, LOWER_BACK), 2),
        ex("db_shoulder_press", "Press de hombros con mancuernas", VERTICAL_PUSH, COMPOUND, setOf(SHOULDERS), setOf(TRICEPS), setOf(DUMBBELL), setOf(SHOULDER)),
        ex("machine_shoulder_press", "Press de hombros en máquina", VERTICAL_PUSH, COMPOUND, setOf(SHOULDERS), setOf(TRICEPS), setOf(MACHINE), setOf(SHOULDER)),
        ex("kb_press", "Press de hombro con kettlebell", VERTICAL_PUSH, COMPOUND, setOf(SHOULDERS), setOf(TRICEPS), setOf(KETTLEBELL), setOf(SHOULDER), 2),
        ex("pike_push_up", "Flexiones en pica", VERTICAL_PUSH, COMPOUND, setOf(SHOULDERS), setOf(TRICEPS), setOf(BODYWEIGHT), setOf(SHOULDER, WRIST), 2),
        ex("band_shoulder_press", "Press de hombros con banda", VERTICAL_PUSH, COMPOUND, setOf(SHOULDERS), setOf(TRICEPS), setOf(BANDS), setOf(SHOULDER)),
        // ---- Hombro (aislamiento) ----
        ex("db_lateral_raise", "Elevaciones laterales con mancuernas", ISO, ISOLATION, setOf(SHOULDERS), equipment = setOf(DUMBBELL)),
        ex("cable_lateral_raise", "Elevaciones laterales en polea", ISO, ISOLATION, setOf(SHOULDERS), equipment = setOf(CABLE)),
        ex("band_lateral_raise", "Elevaciones laterales con banda", ISO, ISOLATION, setOf(SHOULDERS), equipment = setOf(BANDS)),
        ex("face_pull", "Face pull en polea", ISO, ISOLATION, setOf(SHOULDERS), setOf(BACK), setOf(CABLE)),
        ex("band_pull_apart", "Aperturas posteriores con banda", ISO, ISOLATION, setOf(SHOULDERS), setOf(BACK), setOf(BANDS)),
        // ---- Tirón horizontal ----
        ex("barbell_row", "Remo con barra", HORIZONTAL_PULL, COMPOUND, setOf(BACK), setOf(BICEPS, SHOULDERS), setOf(BARBELL), setOf(LOWER_BACK), 2),
        ex("db_row", "Remo con mancuerna a una mano", HORIZONTAL_PULL, COMPOUND, setOf(BACK), setOf(BICEPS, SHOULDERS), setOf(DUMBBELL)),
        ex("db_bent_row", "Remo inclinado con mancuernas", HORIZONTAL_PULL, COMPOUND, setOf(BACK), setOf(BICEPS, SHOULDERS), setOf(DUMBBELL), setOf(LOWER_BACK)),
        ex("cable_row", "Remo sentado en polea", HORIZONTAL_PULL, COMPOUND, setOf(BACK), setOf(BICEPS, SHOULDERS), setOf(CABLE)),
        ex("machine_row", "Remo en máquina", HORIZONTAL_PULL, COMPOUND, setOf(BACK), setOf(BICEPS, SHOULDERS), setOf(MACHINE)),
        ex("band_row", "Remo con banda", HORIZONTAL_PULL, COMPOUND, setOf(BACK), setOf(BICEPS), setOf(BANDS)),
        ex("table_row", "Remo invertido bajo una mesa", HORIZONTAL_PULL, COMPOUND, setOf(BACK), setOf(BICEPS), setOf(BODYWEIGHT), setOf(SHOULDER), 2),
        ex("superman", "Superman en el suelo", ISO, ISOLATION, setOf(BACK), setOf(GLUTES), setOf(BODYWEIGHT), setOf(LOWER_BACK)),
        // ---- Tirón vertical ----        // ---- Tirón vertical ----
        ex("pull_up", "Dominadas", VERTICAL_PULL, COMPOUND, setOf(BACK), setOf(BICEPS), setOf(PULL_UP_BAR), setOf(SHOULDER, ELBOW), 3),
        ex("lat_pulldown", "Jalón al pecho", VERTICAL_PULL, COMPOUND, setOf(BACK), setOf(BICEPS), setOf(CABLE), setOf(SHOULDER)),
        ex("band_pulldown", "Jalón con banda", VERTICAL_PULL, COMPOUND, setOf(BACK), setOf(BICEPS), setOf(BANDS), setOf(SHOULDER)),
        // ---- Brazos ----
        ex("db_curl", "Curl de bíceps con mancuernas", ISO, ISOLATION, setOf(BICEPS), equipment = setOf(DUMBBELL), contra = setOf(ELBOW)),
        ex("barbell_curl", "Curl de bíceps con barra", ISO, ISOLATION, setOf(BICEPS), equipment = setOf(BARBELL), contra = setOf(ELBOW, WRIST)),
        ex("cable_curl", "Curl de bíceps en polea", ISO, ISOLATION, setOf(BICEPS), equipment = setOf(CABLE), contra = setOf(ELBOW)),
        ex("band_curl", "Curl de bíceps con banda", ISO, ISOLATION, setOf(BICEPS), equipment = setOf(BANDS), contra = setOf(ELBOW)),
        ex("cable_pushdown", "Extensión de tríceps en polea", ISO, ISOLATION, setOf(TRICEPS), equipment = setOf(CABLE), contra = setOf(ELBOW)),
        ex("db_overhead_ext", "Extensión de tríceps sobre la cabeza", ISO, ISOLATION, setOf(TRICEPS), equipment = setOf(DUMBBELL), contra = setOf(ELBOW, SHOULDER)),
        ex("band_pushdown", "Extensión de tríceps con banda", ISO, ISOLATION, setOf(TRICEPS), equipment = setOf(BANDS), contra = setOf(ELBOW)),
        ex("diamond_push_up", "Flexiones diamante", HORIZONTAL_PUSH, COMPOUND, setOf(TRICEPS), setOf(CHEST), setOf(BODYWEIGHT), setOf(WRIST, ELBOW), 2),
        // ---- Gemelos ----
        ex("calf_raise", "Elevación de talones de pie", ISO, ISOLATION, setOf(CALVES), equipment = setOf(BODYWEIGHT), contra = setOf(ANKLE)),
        ex("machine_calf_raise", "Elevación de talones en máquina", ISO, ISOLATION, setOf(CALVES), equipment = setOf(MACHINE), contra = setOf(ANKLE)),
        // ---- Core ----
        ex("plank", "Plancha", CORE, ISOLATION, setOf(ABS), equipment = setOf(BODYWEIGHT), timed = true),
        ex("dead_bug", "Dead bug", CORE, ISOLATION, setOf(ABS), equipment = setOf(BODYWEIGHT)),
        ex("cable_crunch", "Crunch en polea", CORE, ISOLATION, setOf(ABS), equipment = setOf(CABLE), contra = setOf(LOWER_BACK)),
        ex("pallof_press", "Press Pallof", CORE, ISOLATION, setOf(ABS), equipment = setOf(CABLE)),
        ex("hanging_knee_raise", "Elevación de rodillas colgado", CORE, ISOLATION, setOf(ABS), equipment = setOf(PULL_UP_BAR), contra = setOf(SHOULDER), skill = 2),
    )

    /** Ejercicio de equilibrio para mayores de 65 (regla OLDER_BALANCE). No suma volumen muscular. */
    val balance: Exercise = ex(
        "single_leg_balance", "Equilibrio a una pierna (con apoyo cerca)", CORE, ISOLATION,
        setOf(CALVES), equipment = setOf(BODYWEIGHT), contra = setOf(ANKLE), timed = true,
    )

    private val everything: List<Exercise> = all + balance

    fun byId(id: String): Exercise? = everything.firstOrNull { it.id == id }

    /**
     * UUID estable para Supabase (tabla `exercise`): UUID v3 de "gymapp:" + id.
     * Lo reproduce tools/base_exercises/gen_seed.py; no cambiar el prefijo ni las ids publicadas.
     */
    fun uuidOf(id: String): String = UUID.nameUUIDFromBytes("gymapp:$id".toByteArray(Charsets.UTF_8)).toString()

    private val byUuid: Map<String, Exercise> = everything.associateBy { uuidOf(it.id) }

    fun byUuid(uuid: String): Exercise? = byUuid[uuid]
}

/** Equipamiento típico por perfil (pregunta "Equipamiento" del cuestionario, PLAN.md §3.1). */
enum class EquipmentPreset(val labelEs: String, val equipment: Set<Equipment>) {
    FULL_GYM("Gym completo", Equipment.entries.toSet()),
    HOME_GYM("Home gym", setOf(BARBELL, DUMBBELL, KETTLEBELL, BENCH, PULL_UP_BAR, BANDS, BODYWEIGHT)),
    DUMBBELLS("Mancuernas", setOf(DUMBBELL, BODYWEIGHT)),
    BANDS_ONLY("Bandas", setOf(BANDS, BODYWEIGHT)),
    BODYWEIGHT_ONLY("Peso corporal", setOf(BODYWEIGHT)),
}
