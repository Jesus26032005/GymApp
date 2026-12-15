package com.gymapp.core.engine

import com.gymapp.core.evidence.EvidenceCatalog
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

/** Un día de la división con los músculos que trabaja. */
data class DayTemplate(val name: String, val muscles: Set<MuscleGroup>)

data class Split(
    val name: String,
    val days: List<DayTemplate>,
    /** Reglas de evidencia que justifican la elección. */
    val ruleCodes: List<String>,
) {
    /** Veces por semana que se entrena cada músculo. */
    fun weeklyFrequency(): Map<MuscleGroup, Int> =
        MuscleGroup.entries.associateWith { m -> days.count { m in it.muscles } }
}

/**
 * Elige la división según los días disponibles, garantizando que cada
 * músculo mayor se entrene ≥ 2 veces por semana (ACSM 2026, regla FREQ_2X).
 */
object SplitSelector {

    const val MIN_DAYS = 2 // mínimo OMS para la salud
    const val MAX_DAYS = 6

    private val FULL = setOf(CHEST, BACK, SHOULDERS, QUADS, HAMSTRINGS, GLUTES, BICEPS, TRICEPS, ABS)
    private val UPPER = setOf(CHEST, BACK, SHOULDERS, BICEPS, TRICEPS)
    private val LOWER = setOf(QUADS, HAMSTRINGS, GLUTES, CALVES, ABS)
    private val PUSH = setOf(CHEST, SHOULDERS, TRICEPS)
    private val PULL = setOf(BACK, BICEPS)
    private val LEGS = setOf(QUADS, HAMSTRINGS, GLUTES, CALVES, ABS)

    fun select(daysPerWeek: Int): Split {
        require(daysPerWeek in MIN_DAYS..MAX_DAYS) {
            "Días por semana fuera de rango ($MIN_DAYS–$MAX_DAYS): $daysPerWeek"
        }
        val rules = listOf(EvidenceCatalog.FREQ_2X, EvidenceCatalog.HEALTH_MIN_2D)
        return when (daysPerWeek) {
            2 -> Split("Full Body A/B", listOf(DayTemplate("Full Body A", FULL), DayTemplate("Full Body B", FULL)), rules + EvidenceCatalog.BEGINNER_SIMPLE)
            3 -> Split("Full Body A/B/C", listOf("A", "B", "C").map { DayTemplate("Full Body $it", FULL) }, rules + EvidenceCatalog.BEGINNER_SIMPLE)
            4 -> Split(
                "Upper / Lower",
                listOf(DayTemplate("Upper A", UPPER), DayTemplate("Lower A", LOWER), DayTemplate("Upper B", UPPER), DayTemplate("Lower B", LOWER)),
                rules,
            )
            5 -> Split(
                "Upper / Lower + PPL",
                listOf(DayTemplate("Upper", UPPER), DayTemplate("Lower", LOWER), DayTemplate("Push", PUSH), DayTemplate("Pull", PULL), DayTemplate("Legs", LEGS)),
                rules,
            )
            else -> Split(
                "Push / Pull / Legs ×2",
                listOf("A", "B").flatMap { s -> listOf(DayTemplate("Push $s", PUSH), DayTemplate("Pull $s", PULL), DayTemplate("Legs $s", LEGS)) },
                rules,
            )
        }
    }
}
