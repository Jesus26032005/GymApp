package com.gymapp.core.model

/** Objetivo principal elegido en el onboarding. */
enum class Goal { HEALTH, HYPERTROPHY, STRENGTH, FAT_LOSS, POWER }

/** Experiencia con entrenamiento de fuerza. */
enum class Experience { NONE, BEGINNER, INTERMEDIATE, ADVANCED }

/** Región corporal; se usa para agrupar músculos en las divisiones (splits). */
enum class BodyRegion { UPPER, LOWER, CORE }

/**
 * Grupos musculares del motor. Los códigos coinciden con la tabla `muscle` de Supabase.
 * [major] = grupo grande sujeto a la regla de frecuencia ≥ 2/semana (ACSM 2026).
 */
enum class MuscleGroup(val code: String, val nameEs: String, val region: BodyRegion, val major: Boolean) {
    CHEST("chest", "Pecho", BodyRegion.UPPER, true),
    BACK("back", "Espalda", BodyRegion.UPPER, true),
    SHOULDERS("shoulders", "Hombros", BodyRegion.UPPER, true),
    BICEPS("biceps", "Bíceps", BodyRegion.UPPER, false),
    TRICEPS("triceps", "Tríceps", BodyRegion.UPPER, false),
    FOREARMS("forearms", "Antebrazos", BodyRegion.UPPER, false),
    QUADS("quads", "Cuádriceps", BodyRegion.LOWER, true),
    HAMSTRINGS("hamstrings", "Isquiotibiales", BodyRegion.LOWER, true),
    GLUTES("glutes", "Glúteos", BodyRegion.LOWER, true),
    CALVES("calves", "Gemelos", BodyRegion.LOWER, false),
    ABS("abs", "Abdomen", BodyRegion.CORE, false);

    companion object {
        fun fromCode(code: String): MuscleGroup? = entries.firstOrNull { it.code == code }
    }
}

/** Patrón de movimiento: garantiza que una rutina cubra todos los patrones básicos. */
enum class MovementPattern(val code: String) {
    SQUAT("squat"), HINGE("hinge"), LUNGE("lunge"),
    HORIZONTAL_PUSH("h_push"), VERTICAL_PUSH("v_push"),
    HORIZONTAL_PULL("h_pull"), VERTICAL_PULL("v_pull"),
    CORE("core"), ISOLATION("isolation"), UNCLASSIFIED("unclassified"),
}

enum class Mechanic { COMPOUND, ISOLATION }

enum class Equipment(val code: String, val nameEs: String) {
    BARBELL("barbell", "Barra"),
    DUMBBELL("dumbbell", "Mancuernas"),
    KETTLEBELL("kettlebell", "Kettlebell"),
    MACHINE("machine", "Máquina"),
    CABLE("cable", "Polea"),
    BANDS("bands", "Bandas"),
    BENCH("bench", "Banco"),
    PULL_UP_BAR("pull_up_bar", "Barra de dominadas"),
    BODYWEIGHT("bodyweight", "Peso corporal"),
}

/** Zonas que el usuario puede marcar como lesionadas para excluir ejercicios. */
enum class BodyArea { SHOULDER, ELBOW, WRIST, LOWER_BACK, HIP, KNEE, ANKLE }

data class Exercise(
    val id: String,
    val nameEs: String,
    val pattern: MovementPattern,
    val mechanic: Mechanic,
    val primaryMuscles: Set<MuscleGroup>,
    val secondaryMuscles: Set<MuscleGroup> = emptySet(),
    val equipment: Set<Equipment> = emptySet(),
    val contraindications: Set<BodyArea> = emptySet(),
    /** Exigencia técnica: 1 sencillo (máquinas, guiados) · 2 medio · 3 alto (barra libre, dominadas). */
    val skill: Int = 1,
    /** Se mide en segundos (plancha, equilibrio) en lugar de repeticiones. */
    val timed: Boolean = false,
) {
    init {
        require(primaryMuscles.isNotEmpty()) { "El ejercicio $id necesita al menos un músculo primario" }
        require(skill in 1..3) { "skill fuera de rango en $id" }
    }
}
