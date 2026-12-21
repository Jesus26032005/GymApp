package com.gymapp.core.engine.session

import com.gymapp.core.evidence.EvidenceCatalog
import com.gymapp.core.model.BodyRegion
import com.gymapp.core.model.Equipment
import com.gymapp.core.model.Exercise
import kotlin.math.roundToInt

/** Lo planificado para un ejercicio en el día (viene de routine_exercise). */
data class PlannedSets(val sets: Int, val repMin: Int, val repMax: Int, val targetRir: Int?, val restSeconds: Int)

/** Serie registrada en la sesión anterior con ese ejercicio. */
data class PreviousSet(val weightKg: Double?, val reps: Int?, val rir: Int?)

/** Valores con los que se rellena cada serie: el usuario solo toca "Hecho" si coinciden. */
data class SuggestedSet(val weightKg: Double?, val reps: Int)

data class ProgressionHint(val textEs: String, val ruleCode: String)

data class ExerciseSuggestion(val sets: List<SuggestedSet>, val hint: ProgressionHint?)

/**
 * Autocompletado con la última sesión y doble progresión (PLAN.md §3.3, regla PROGRESSION_2_10):
 * si en la sesión anterior todas las series llegaron al tope del rango sin bajar del RIR objetivo,
 * se propone subir la carga (2,5 % tren superior, 5 % tren inferior, redondeado al incremento del equipo)
 * y volver al mínimo del rango. Si no, se repite la carga y se intenta sumar repeticiones.
 */
object SessionCoach {

    const val UPPER_INCREASE = 0.025
    const val LOWER_INCREASE = 0.05

    fun suggest(exercise: Exercise, plan: PlannedSets, previous: List<PreviousSet>): ExerciseSuggestion {
        val done = previous.filter { it.reps != null }
        if (done.isEmpty()) {
            return ExerciseSuggestion(List(plan.sets) { SuggestedSet(null, plan.repMin) }, null)
        }
        val bodyweight = exercise.equipment == setOf(Equipment.BODYWEIGHT)
        val reachedTop = done.size >= plan.sets &&
            done.take(plan.sets).all { (it.reps ?: 0) >= plan.repMax && (plan.targetRir == null || it.rir == null || it.rir >= plan.targetRir) }
        val lastWeight = done.mapNotNull { it.weightKg }.maxOrNull()

        if (reachedTop) {
            if (bodyweight || lastWeight == null || lastWeight <= 0.0) {
                val unit = if (exercise.timed) "segundos" else "repeticiones"
                return ExerciseSuggestion(
                    List(plan.sets) { SuggestedSet(lastWeight, plan.repMax) },
                    ProgressionHint(
                        "Llegaste al tope del rango: prueba una variante más difícil o añade lastre; si no, suma $unit poco a poco.",
                        EvidenceCatalog.PROGRESSION_2_10,
                    ),
                )
            }
            val next = increase(lastWeight, exercise)
            return ExerciseSuggestion(
                List(plan.sets) { SuggestedSet(next, plan.repMin) },
                ProgressionHint(
                    "Completaste ${plan.repMax} repeticiones en todas las series: sube a ${formatKg(next)} kg y vuelve a ${plan.repMin}.",
                    EvidenceCatalog.PROGRESSION_2_10,
                ),
            )
        }

        // Misma carga; cada serie parte de lo que hiciste la vez anterior (al menos el mínimo del rango)
        return ExerciseSuggestion(
            List(plan.sets) { i ->
                val prev = done.getOrNull(i) ?: done.last()
                SuggestedSet(prev.weightKg, (prev.reps ?: plan.repMin).coerceIn(plan.repMin, plan.repMax))
            },
            null,
        )
    }

    /** Incremento mínimo realista según el equipo (discos de 1,25 kg por lado, mancuernas de 2 en 2…). */
    fun step(exercise: Exercise): Double = when {
        Equipment.BARBELL in exercise.equipment -> 2.5
        Equipment.DUMBBELL in exercise.equipment || Equipment.KETTLEBELL in exercise.equipment -> 2.0
        else -> 2.5 // máquinas y poleas: placas típicas de 2,5 kg
    }

    fun increase(weightKg: Double, exercise: Exercise): Double {
        val lower = exercise.primaryMuscles.any { it.region == BodyRegion.LOWER }
        val pct = if (lower) LOWER_INCREASE else UPPER_INCREASE
        val step = step(exercise)
        val rounded = ((weightKg * (1 + pct)) / step).roundToInt() * step
        return maxOf(rounded, weightKg + step) // siempre al menos un incremento
    }

    fun formatKg(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString() else "%.2f".format(value).trimEnd('0').trimEnd('.', ',').replace('.', ',')
}
