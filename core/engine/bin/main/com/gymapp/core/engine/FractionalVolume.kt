package com.gymapp.core.engine

import com.gymapp.core.model.Exercise
import com.gymapp.core.model.MuscleGroup

/** Ejercicio planificado con su número de series semanales. */
data class PlannedExercise(val exercise: Exercise, val weeklySets: Int)

/**
 * Cuenta series por músculo con el método fraccional (Pelland et al. 2024):
 * músculo primario = 1 serie, secundario = 0,5.
 */
object FractionalVolume {
    const val PRIMARY_WEIGHT = 1.0
    const val SECONDARY_WEIGHT = 0.5

    fun weeklySetsByMuscle(plan: List<PlannedExercise>): Map<MuscleGroup, Double> {
        val totals = MuscleGroup.entries.associateWith { 0.0 }.toMutableMap()
        for ((exercise, sets) in plan) {
            exercise.primaryMuscles.forEach { totals[it] = totals.getValue(it) + sets * PRIMARY_WEIGHT }
            (exercise.secondaryMuscles - exercise.primaryMuscles).forEach {
                totals[it] = totals.getValue(it) + sets * SECONDARY_WEIGHT
            }
        }
        return totals
    }
}
