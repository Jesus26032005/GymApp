package com.gymapp.core.engine.library

import com.gymapp.core.model.Exercise

/**
 * Empareja nombres de ejercicio de otras apps (exportaciones CSV de Strong y Hevy, en inglés)
 * o de nuestro propio CSV con el catálogo base. Solo equivalencias claras: lo que no encaja
 * se informa al usuario en vez de adivinarlo.
 */
object ExerciseAliases {

    /** "Bench Press (Barbell)" → "bench press barbell". */
    fun key(name: String): String =
        ExerciseFinder.normalize(name).replace(Regex("[^a-z0-9]+"), " ").trim()

    private val english: Map<String, List<String>> = mapOf(
        "back_squat" to listOf("squat barbell", "back squat barbell", "back squat", "barbell squat", "full squat barbell"),
        "goblet_squat" to listOf("goblet squat", "goblet squat dumbbell"),
        "kb_goblet_squat" to listOf("goblet squat kettlebell"),
        "leg_press" to listOf("leg press", "leg press machine"),
        "bw_squat" to listOf("squat bodyweight", "air squat", "bodyweight squat"),
        "db_split_squat" to listOf("bulgarian split squat", "bulgarian split squat dumbbell", "split squat dumbbell"),
        "db_reverse_lunge" to listOf("reverse lunge dumbbell", "lunge dumbbell"),
        "reverse_lunge" to listOf("reverse lunge", "lunge", "lunge bodyweight", "reverse lunge bodyweight"),
        "db_step_up" to listOf("step up", "step up dumbbell"),
        "deadlift" to listOf("deadlift", "deadlift barbell", "conventional deadlift"),
        "rdl" to listOf("romanian deadlift", "romanian deadlift barbell"),
        "db_rdl" to listOf("romanian deadlift dumbbell"),
        "kb_swing" to listOf("kettlebell swing", "swing kettlebell"),
        "hip_thrust" to listOf("hip thrust", "hip thrust barbell"),
        "glute_bridge" to listOf("glute bridge"),
        "db_sl_rdl" to listOf("single leg romanian deadlift dumbbell"),
        "nordic_curl" to listOf("nordic curl", "nordic hamstring curl"),
        "leg_curl" to listOf("leg curl", "leg curl machine", "lying leg curl machine", "seated leg curl machine"),
        "leg_extension" to listOf("leg extension", "leg extension machine"),
        "bench_press" to listOf("bench press", "bench press barbell"),
        "db_bench_press" to listOf("bench press dumbbell", "dumbbell bench press"),
        "incline_db_press" to listOf("incline bench press dumbbell", "incline dumbbell press"),
        "db_floor_press" to listOf("floor press dumbbell"),
        "machine_chest_press" to listOf("chest press machine"),
        "push_up" to listOf("push up", "push ups", "pushup"),
        "incline_push_up" to listOf("incline push up"),
        "decline_push_up" to listOf("decline push up"),
        "cable_fly" to listOf("cable fly", "cable crossover", "chest fly cable"),
        "ohp" to listOf("overhead press", "overhead press barbell", "military press", "strict military press barbell", "shoulder press barbell"),
        "db_shoulder_press" to listOf("shoulder press dumbbell", "overhead press dumbbell", "seated overhead press dumbbell"),
        "machine_shoulder_press" to listOf("shoulder press machine"),
        "pike_push_up" to listOf("pike push up"),
        "db_lateral_raise" to listOf("lateral raise", "lateral raise dumbbell"),
        "cable_lateral_raise" to listOf("lateral raise cable"),
        "band_lateral_raise" to listOf("lateral raise band"),
        "face_pull" to listOf("face pull", "face pull cable"),
        "barbell_row" to listOf("bent over row barbell", "barbell row", "pendlay row barbell"),
        "db_row" to listOf("dumbbell row", "single arm row dumbbell", "bent over one arm row dumbbell"),
        "db_bent_row" to listOf("bent over row dumbbell"),
        "cable_row" to listOf("seated row cable", "seated cable row", "seated cable row v grip cable"),
        "machine_row" to listOf("seated row machine", "row machine"),
        "table_row" to listOf("inverted row", "inverted row bodyweight"),
        "pull_up" to listOf("pull up", "pull ups", "pullup", "chin up", "chin ups"),
        "lat_pulldown" to listOf("lat pulldown", "lat pulldown cable", "lat pulldown machine"),
        "db_curl" to listOf("bicep curl dumbbell", "biceps curl dumbbell", "dumbbell curl"),
        "barbell_curl" to listOf("bicep curl barbell", "barbell curl"),
        "cable_curl" to listOf("bicep curl cable"),
        "cable_pushdown" to listOf("triceps pushdown", "tricep pushdown", "triceps pushdown cable", "triceps pushdown cable straight bar", "triceps rope pushdown"),
        "db_overhead_ext" to listOf("triceps extension dumbbell", "overhead triceps extension dumbbell"),
        "diamond_push_up" to listOf("diamond push up"),
        "calf_raise" to listOf("calf raise", "standing calf raise", "standing calf raise bodyweight"),
        "machine_calf_raise" to listOf("calf raise machine", "seated calf raise machine", "standing calf raise machine"),
        "plank" to listOf("plank"),
        "dead_bug" to listOf("dead bug"),
        "cable_crunch" to listOf("cable crunch"),
        "pallof_press" to listOf("pallof press"),
        "hanging_knee_raise" to listOf("hanging knee raise"),
    )

    private val index: Map<String, String> = buildMap {
        BaseExerciseLibrary.all.forEach { put(key(it.nameEs), it.id) }
        english.forEach { (id, names) -> names.forEach { put(key(it), "base:$id") } }
    }

    /** [idOrName]: id del catálogo ("base:bench_press") o un nombre en español o inglés. */
    fun resolve(idOrName: String): Exercise? =
        BaseExerciseLibrary.byId(idOrName.trim()) ?: index[key(idOrName)]?.let(BaseExerciseLibrary::byId)

    /** Ids con alias en inglés (para el test que comprueba que todos existen). */
    internal val aliasedIds: Set<String> get() = english.keys.map { "base:$it" }.toSet()
}
