package com.gymapp.core.engine

import com.gymapp.core.engine.library.BaseExerciseLibrary
import com.gymapp.core.engine.library.EquipmentPreset
import com.gymapp.core.engine.library.ExerciseFinder
import com.gymapp.core.engine.library.ExerciseQuery
import com.gymapp.core.engine.library.RoutineTemplates
import com.gymapp.core.evidence.EvidenceCatalog
import com.gymapp.core.model.BodyArea
import com.gymapp.core.model.Equipment
import com.gymapp.core.model.MovementPattern
import com.gymapp.core.model.MuscleGroup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExerciseLibraryTest {
    private fun ids(list: List<com.gymapp.core.model.Exercise>) = list.map { it.id }

    @Test
    fun searchIgnoresAccentsAndCase() {
        val found = ids(ExerciseFinder.search(ExerciseQuery(text = "BICEPS curl")))
        assertTrue("base:db_curl" in found && "base:barbell_curl" in found)
        assertFalse("base:leg_curl" in found) // "curl femoral" no trabaja bíceps
        assertTrue("base:nordic_curl" in ids(ExerciseFinder.search(ExerciseQuery(text = "nordico"))))
    }

    @Test
    fun muscleFilterPutsPrimaryMoversFirst() {
        val triceps = ExerciseFinder.search(ExerciseQuery(muscle = MuscleGroup.TRICEPS))
        assertTrue(triceps.isNotEmpty())
        val firstSecondary = triceps.indexOfFirst { MuscleGroup.TRICEPS !in it.primaryMuscles }
        assertTrue(firstSecondary == -1 || triceps.drop(firstSecondary).none { MuscleGroup.TRICEPS in it.primaryMuscles })
    }

    @Test
    fun equipmentAndInjuriesFilter() {
        val home = ExerciseFinder.search(ExerciseQuery(equipment = setOf(Equipment.DUMBBELL)))
        assertTrue(home.all { ex -> ex.equipment.all { it == Equipment.DUMBBELL || it == Equipment.BODYWEIGHT } })
        val knee = ExerciseFinder.search(ExerciseQuery(injuries = setOf(BodyArea.KNEE)))
        assertTrue(knee.none { BodyArea.KNEE in it.contraindications })
        val shown = ExerciseFinder.search(ExerciseQuery(injuries = setOf(BodyArea.KNEE), showContraindicated = true))
        assertEquals(ExerciseFinder.catalog.size, shown.size)
    }

    @Test
    fun alternativesKeepTheMovementAndRespectEquipment() {
        val bench = BaseExerciseLibrary.byId("base:bench_press")!!
        val alts = ExerciseFinder.alternatives(bench, EquipmentPreset.HOME_GYM.equipment, emptySet())
        assertTrue(alts.isNotEmpty())
        assertTrue(alts.all { it.pattern == MovementPattern.HORIZONTAL_PUSH && it.id != bench.id })
        assertTrue(alts.all { ExerciseFinder.fits(it, EquipmentPreset.HOME_GYM.equipment, emptySet()) })
        assertEquals("base:db_bench_press", alts.first().id) // mismo músculo principal, misma mecánica, técnica más parecida

        val curl = BaseExerciseLibrary.byId("base:db_curl")!!
        assertTrue(ExerciseFinder.alternatives(curl, null, emptySet()).all { MuscleGroup.BICEPS in it.primaryMuscles })
        assertTrue(ExerciseFinder.alternatives(curl, null, setOf(BodyArea.ELBOW)).none { BodyArea.ELBOW in it.contraindications })
    }

    @Test
    fun everyTemplateGeneratesARoutineWithItsDaysAndACitedRule() {
        RoutineTemplates.all.forEach { t ->
            EvidenceCatalog.get(t.ruleCode)
            val routine = RoutineGenerator.generate(t.toRequest(emptySet(), age = 30, parqPositive = false))
            assertEquals(t.daysPerWeek, routine.days.size, t.id)
            assertTrue(routine.days.all { it.exercises.isNotEmpty() }, t.id)
            assertTrue(routine.warnings.isEmpty(), "${t.id}: ${routine.warnings}") // una plantilla debe cumplir sus propios mínimos
        }
        assertEquals(RoutineTemplates.all.size, RoutineTemplates.all.map { it.id }.toSet().size)
    }

    @Test
    fun templatesKeepThePersonsInjuries() {
        val t = RoutineTemplates.byId("full_body_3")!!
        val routine = RoutineGenerator.generate(t.toRequest(setOf(BodyArea.KNEE), age = null, parqPositive = false))
        assertTrue(routine.days.flatMap { it.exercises }.none { BodyArea.KNEE in it.exercise.contraindications })
    }
}
