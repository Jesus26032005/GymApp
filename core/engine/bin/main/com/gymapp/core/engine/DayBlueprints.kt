package com.gymapp.core.engine

import com.gymapp.core.model.Mechanic
import com.gymapp.core.model.Mechanic.COMPOUND
import com.gymapp.core.model.Mechanic.ISOLATION
import com.gymapp.core.model.MovementPattern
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

/**
 * Hueco de un día: "un ejercicio cuyo músculo primario sea [muscle]".
 * [pattern] restringe el patrón de movimiento (null = cualquiera); [mechanic] marca el orden:
 * los compuestos van primero y los de aislamiento después (PLAN.md §3.2 paso 3).
 */
data class Slot(val muscle: MuscleGroup, val pattern: MovementPattern?, val mechanic: Mechanic)

/**
 * Plantillas de cada tipo de día. Las variantes (A/B/C) cambian el patrón o el ángulo
 * para repartir el estímulo y cubrir los patrones básicos a lo largo de la semana.
 */
object DayBlueprints {

    private fun c(m: MuscleGroup, p: MovementPattern) = Slot(m, p, COMPOUND)
    private fun i(m: MuscleGroup) = Slot(m, null, ISOLATION)

    fun slots(kind: DayKind, variant: Int): List<Slot> = when (kind) {
        DayKind.FULL -> when (variant % 3) {
            0 -> listOf(c(QUADS, SQUAT), c(CHEST, HORIZONTAL_PUSH), c(BACK, VERTICAL_PULL), c(HAMSTRINGS, HINGE), i(SHOULDERS), i(ABS))
            1 -> listOf(c(GLUTES, HINGE), c(CHEST, HORIZONTAL_PUSH), c(BACK, HORIZONTAL_PULL), c(QUADS, LUNGE), c(SHOULDERS, VERTICAL_PUSH), i(BICEPS), i(TRICEPS))
            else -> listOf(c(QUADS, SQUAT), c(CHEST, HORIZONTAL_PUSH), c(BACK, VERTICAL_PULL), i(HAMSTRINGS), c(SHOULDERS, VERTICAL_PUSH), i(CALVES), i(ABS))
        }
        DayKind.UPPER -> when (variant % 2) {
            0 -> listOf(c(CHEST, HORIZONTAL_PUSH), c(BACK, HORIZONTAL_PULL), c(SHOULDERS, VERTICAL_PUSH), c(BACK, VERTICAL_PULL), i(BICEPS), i(TRICEPS))
            else -> listOf(c(BACK, VERTICAL_PULL), c(CHEST, HORIZONTAL_PUSH), c(BACK, HORIZONTAL_PULL), i(SHOULDERS), i(CHEST), i(TRICEPS), i(BICEPS))
        }
        DayKind.LOWER, DayKind.LEGS -> when (variant % 2) {
            0 -> listOf(c(QUADS, SQUAT), c(HAMSTRINGS, HINGE), c(QUADS, LUNGE), i(HAMSTRINGS), i(CALVES), i(ABS))
            else -> listOf(c(GLUTES, HINGE), c(QUADS, SQUAT), i(HAMSTRINGS), i(QUADS), i(CALVES), i(ABS))
        }
        DayKind.PUSH -> when (variant % 2) {
            0 -> listOf(c(CHEST, HORIZONTAL_PUSH), c(SHOULDERS, VERTICAL_PUSH), c(CHEST, HORIZONTAL_PUSH), i(SHOULDERS), i(TRICEPS))
            else -> listOf(c(SHOULDERS, VERTICAL_PUSH), c(CHEST, HORIZONTAL_PUSH), i(CHEST), i(SHOULDERS), i(TRICEPS))
        }
        DayKind.PULL -> when (variant % 2) {
            0 -> listOf(c(BACK, VERTICAL_PULL), c(BACK, HORIZONTAL_PULL), i(SHOULDERS), i(BICEPS), i(ABS))
            else -> listOf(c(BACK, HORIZONTAL_PULL), c(BACK, VERTICAL_PULL), c(HAMSTRINGS, HINGE), i(SHOULDERS), i(BICEPS))
        }
    }
}
