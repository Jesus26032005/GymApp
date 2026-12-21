package com.gymapp.core.engine

import com.gymapp.core.engine.library.BaseExerciseLibrary
import com.gymapp.core.engine.library.EquipmentPreset
import com.gymapp.core.evidence.EvidenceCatalog
import com.gymapp.core.model.BodyArea
import com.gymapp.core.model.Equipment
import com.gymapp.core.model.Experience
import com.gymapp.core.model.Goal
import com.gymapp.core.model.Mechanic
import com.gymapp.core.model.MuscleGroup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RoutineGeneratorTest {

    private val minuteOptions = listOf(30, 45, 60, 75, 90)

    /** Todas las combinaciones del cuestionario: 5 objetivos × 4 niveles × 5 días × 5 duraciones × 5 equipos. */
    private fun everyRequest(): Sequence<RoutineRequest> = sequence {
        for (goal in Goal.entries) for (exp in Experience.entries) for (days in 2..6)
            for (minutes in minuteOptions) for (preset in EquipmentPreset.entries) {
                yield(RoutineRequest(goal, exp, days, minutes, preset.equipment))
            }
    }

    private val routines by lazy { everyRequest().map { RoutineGenerator.generate(it) }.toList() }

    @Test
    fun coversTheWholeQuestionnaire() {
        assertEquals(2500, routines.size)
    }

    @Test
    fun noMuscleExceedsWeeklyCap() {
        routines.forEach { r ->
            r.weeklySets.forEach { (m, sets) ->
                assertTrue(sets <= VolumeTargets.WEEKLY_CAP, "${r.request}: ${m.nameEs} = $sets")
            }
        }
    }

    @Test
    fun onlyUsesAvailableEquipment() {
        routines.forEach { r ->
            val available = r.request.equipment + Equipment.BODYWEIGHT
            r.days.flatMap { it.exercises }.forEach { p ->
                assertTrue(available.containsAll(p.exercise.equipment), "${p.exercise.nameEs} con ${r.request.equipment}")
            }
        }
    }

    @Test
    fun excludesExercisesThatLoadAnInjuredArea() {
        for (injury in BodyArea.entries) for (days in 2..6) {
            val r = RoutineGenerator.generate(RoutineRequest(Goal.HYPERTROPHY, Experience.INTERMEDIATE, days, injuries = setOf(injury)))
            r.days.flatMap { it.exercises }.forEach { p ->
                assertTrue(injury !in p.exercise.contraindications, "${p.exercise.nameEs} carga $injury")
            }
        }
    }

    @Test
    fun honoursVetoedExercises() {
        val vetoed = setOf("base:leg_press", "base:lat_pulldown")
        val r = RoutineGenerator.generate(RoutineRequest(Goal.HYPERTROPHY, Experience.BEGINNER, 3, excludedExerciseIds = vetoed))
        assertTrue(r.days.flatMap { it.exercises }.none { it.exercise.id in vetoed })
    }

    @Test
    fun everyDayFitsTheTimeOrSaysSo() {
        routines.forEach { r ->
            r.days.forEach { day ->
                assertTrue(
                    day.estimatedMinutes <= r.request.minutesPerSession || r.warnings.any { day.template.name in it },
                    "${r.request}: ${day.template.name} dura ${day.estimatedMinutes} min",
                )
            }
        }
    }

    @Test
    fun everyDayHasAtLeastThreeExercisesAndNoRepeats() {
        routines.forEach { r ->
            r.days.forEach { day ->
                assertTrue(day.exercises.size >= 3, "${r.request}: ${day.template.name} con ${day.exercises.size}")
                assertEquals(day.exercises.size, day.exercises.map { it.exercise.id }.toSet().size)
            }
        }
    }

    @Test
    fun compoundsComeBeforeIsolation() {
        routines.forEach { r ->
            r.days.forEach { day ->
                val mechanics = day.exercises.map { it.exercise.mechanic }
                val firstIsolation = mechanics.indexOf(Mechanic.ISOLATION)
                if (firstIsolation >= 0) {
                    assertTrue(mechanics.drop(firstIsolation).all { it == Mechanic.ISOLATION }, "${day.template.name}: $mechanics")
                }
            }
        }
    }

    @Test
    fun restIsAtLeastSixtySecondsAndNovicesStayAwayFromFailure() {
        routines.forEach { r ->
            r.days.flatMap { it.exercises }.forEach { p ->
                assertTrue(p.prescription.restSeconds >= Prescriptions.MIN_REST_SECONDS)
                if (r.request.experience == Experience.NONE || r.request.experience == Experience.BEGINNER) {
                    assertTrue(p.prescription.rir.first >= 2, "${p.exercise.nameEs}: RIR ${p.prescription.rir}")
                }
            }
        }
    }

    @Test
    fun strengthKeepsTwoToThreeSetsPerCompound() {
        routines.filter { it.request.goal == Goal.STRENGTH || it.request.goal == Goal.POWER }.forEach { r ->
            r.days.flatMap { it.exercises }.filter { it.exercise.mechanic == Mechanic.COMPOUND }.forEach {
                assertTrue(it.sets in 2..3, "${it.exercise.nameEs}: ${it.sets} series")
            }
        }
    }

    @Test
    fun beginnersAvoidHighSkillLifts() {
        routines.filter { it.request.experience == Experience.NONE || it.request.experience == Experience.BEGINNER }.forEach { r ->
            assertTrue(r.days.flatMap { it.exercises }.all { it.exercise.skill <= 2 })
        }
    }

    @Test
    fun beginnerInAFullGymMeetsVolumeAndFrequencyWithoutWarnings() {
        for (goal in Goal.entries) for (exp in listOf(Experience.NONE, Experience.BEGINNER)) for (days in 3..6) {
            val r = RoutineGenerator.generate(RoutineRequest(goal, exp, days, 60, EquipmentPreset.FULL_GYM.equipment))
            assertTrue(r.warnings.isEmpty(), "$goal $exp $days días: ${r.warnings}")
            MuscleGroup.entries.filter { it.major }.forEach { m ->
                assertTrue(r.weeklySets.getValue(m) >= r.minimumSets, "${m.nameEs}: ${r.weeklySets[m]}")
                assertTrue(r.frequency.getValue(m) >= 2, "${m.nameEs}: ${r.frequency[m]} días")
            }
        }
    }

    @Test
    fun missingVolumeIsAlwaysReported() {
        routines.forEach { r ->
            val short = MuscleGroup.entries.filter { it.major && r.weeklySets.getValue(it) < r.minimumSets }
            if (short.isNotEmpty()) assertTrue(r.warnings.any { "series semanales" in it }, "${r.request}: $short")
        }
    }

    @Test
    fun parqPositiveMeansLightLoadsAndAMedicalNote() {
        val r = RoutineGenerator.generate(RoutineRequest(Goal.HYPERTROPHY, Experience.ADVANCED, 4, parqPositive = true))
        assertTrue(r.days.flatMap { it.exercises }.all { it.prescription.rir.first >= 3 && it.exercise.skill <= 2 })
        assertTrue(r.notes.first().textEs.contains("PAR-Q+"))
    }

    @Test
    fun olderAdultsGetBalanceWork() {
        val r = RoutineGenerator.generate(RoutineRequest(Goal.HEALTH, Experience.NONE, 3, age = 70))
        assertTrue(r.days.all { day -> day.exercises.any { it.exercise.id == BaseExerciseLibrary.balance.id } })
        assertTrue(EvidenceCatalog.OLDER_BALANCE in r.ruleCodes)
    }

    @Test
    fun isDeterministic() {
        val req = RoutineRequest(Goal.FAT_LOSS, Experience.INTERMEDIATE, 5, 45, EquipmentPreset.HOME_GYM.equipment)
        assertEquals(RoutineGenerator.generate(req), RoutineGenerator.generate(req))
    }

    @Test
    fun everyCitedRuleExistsInTheCatalog() {
        val known = EvidenceCatalog.rules.map { it.code }.toSet()
        routines.forEach { r ->
            (r.ruleCodes + r.notes.mapNotNull { it.ruleCode }).forEach { assertTrue(it in known, "Regla desconocida: $it") }
        }
    }

    @Test
    fun libraryIdsAreUnique() {
        val ids = BaseExerciseLibrary.all.map { it.id } + BaseExerciseLibrary.balance.id
        assertEquals(ids.size, ids.toSet().size)
    }
}
