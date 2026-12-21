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

/** Tipo de sesión; determina la plantilla de ejercicios (DayBlueprints). */
enum class DayKind { FULL, UPPER, LOWER, PUSH, PULL, LEGS }

/**
 * Un día de la división.
 * [variant] distingue A/B/C del mismo tipo para variar ejercicios entre sesiones.
 */
data class DayTemplate(
    val name: String,
    val kind: DayKind,
    val variant: Int,
    val muscles: Set<MuscleGroup>,
)

data class Split(
    val name: String,
    val days: List<DayTemplate>,
    /** Reglas de evidencia que justifican la elección. */
    val ruleCodes: List<String>,
) {
    /** Veces por semana que se planifica cada músculo. */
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
    private val PULL = setOf(BACK, BICEPS, SHOULDERS)
    private val LEGS = setOf(QUADS, HAMSTRINGS, GLUTES, CALVES, ABS)

    private fun day(name: String, kind: DayKind, variant: Int) = DayTemplate(
        name = name,
        kind = kind,
        variant = variant,
        muscles = when (kind) {
            DayKind.FULL -> FULL
            DayKind.UPPER -> UPPER
            DayKind.LOWER -> LOWER
            DayKind.PUSH -> PUSH
            DayKind.PULL -> PULL
            DayKind.LEGS -> LEGS
        },
    )

    fun select(daysPerWeek: Int): Split {
        require(daysPerWeek in MIN_DAYS..MAX_DAYS) {
            "Días por semana fuera de rango ($MIN_DAYS–$MAX_DAYS): $daysPerWeek"
        }
        val rules = listOf(EvidenceCatalog.FREQ_2X, EvidenceCatalog.HEALTH_MIN_2D)
        return when (daysPerWeek) {
            2 -> Split(
                "Full Body A/B",
                listOf(day("Full Body A", DayKind.FULL, 0), day("Full Body B", DayKind.FULL, 1)),
                rules + EvidenceCatalog.BEGINNER_SIMPLE,
            )
            3 -> Split(
                "Full Body A/B/C",
                listOf("A", "B", "C").mapIndexed { i, s -> day("Full Body $s", DayKind.FULL, i) },
                rules + EvidenceCatalog.BEGINNER_SIMPLE,
            )
            4 -> Split(
                "Upper / Lower",
                listOf(
                    day("Upper A", DayKind.UPPER, 0), day("Lower A", DayKind.LOWER, 0),
                    day("Upper B", DayKind.UPPER, 1), day("Lower B", DayKind.LOWER, 1),
                ),
                rules,
            )
            5 -> Split(
                "Upper / Lower + PPL",
                listOf(
                    day("Upper", DayKind.UPPER, 0), day("Lower", DayKind.LOWER, 0),
                    day("Push", DayKind.PUSH, 0), day("Pull", DayKind.PULL, 0), day("Legs", DayKind.LEGS, 1),
                ),
                rules,
            )
            else -> Split(
                "Push / Pull / Legs ×2",
                listOf(0, 1).flatMap { v ->
                    val s = if (v == 0) "A" else "B"
                    listOf(day("Push $s", DayKind.PUSH, v), day("Pull $s", DayKind.PULL, v), day("Legs $s", DayKind.LEGS, v))
                },
                rules,
            )
        }
    }
}
