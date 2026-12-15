package com.gymapp.core.engine

import com.gymapp.core.model.Exercise
import com.gymapp.core.model.Experience
import com.gymapp.core.model.Mechanic
import com.gymapp.core.model.MovementPattern
import com.gymapp.core.model.MuscleGroup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VolumeAndFractionalTest {

    @Test
    fun volumeTargetsNeverExceedCap() {
        Experience.entries.forEach {
            assertTrue(VolumeTargets.forExperience(it).weeklySets.last <= VolumeTargets.WEEKLY_CAP)
        }
    }

    @Test
    fun beginnersStartAroundTenSets() {
        assertEquals(8..10, VolumeTargets.forExperience(Experience.BEGINNER).weeklySets)
    }

    @Test
    fun secondaryMusclesCountAsHalfSet() {
        val bench = Exercise(
            id = "bench",
            nameEs = "Press de banca",
            pattern = MovementPattern.HORIZONTAL_PUSH,
            mechanic = Mechanic.COMPOUND,
            primaryMuscles = setOf(MuscleGroup.CHEST),
            secondaryMuscles = setOf(MuscleGroup.TRICEPS, MuscleGroup.SHOULDERS),
        )
        val totals = FractionalVolume.weeklySetsByMuscle(listOf(PlannedExercise(bench, 6)))
        assertEquals(6.0, totals[MuscleGroup.CHEST])
        assertEquals(3.0, totals[MuscleGroup.TRICEPS])
        assertEquals(3.0, totals[MuscleGroup.SHOULDERS])
        assertEquals(0.0, totals[MuscleGroup.QUADS])
    }
}
