package com.gymapp.core.engine

import com.gymapp.core.engine.library.BaseExerciseLibrary
import com.gymapp.core.engine.stats.LoggedSet
import com.gymapp.core.engine.stats.RecordKind
import com.gymapp.core.engine.stats.TrainingStats
import com.gymapp.core.model.MuscleGroup
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrainingStatsTest {
    private val zone = ZoneId.of("Europe/Madrid")
    private val bench = BaseExerciseLibrary.byId("base:bench_press")!!
    private val pushUp = BaseExerciseLibrary.byId("base:push_up")!!

    /** 18:00 hora local del día indicado. */
    private fun at(date: String) = LocalDate.parse(date).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()

    private fun set(w: String, date: String, kg: Double?, reps: Int, ex: com.gymapp.core.model.Exercise = bench, type: String = "working") =
        LoggedSet(w, at(date), ex, kg, reps, type)

    @Test
    fun epleyOnlyWithinTenReps() {
        assertEquals(100.0, TrainingStats.estimatedOneRm(100.0, 1))
        assertEquals(80.0 * (1 + 10 / 30.0), TrainingStats.estimatedOneRm(80.0, 10)!!, 1e-9)
        assertNull(TrainingStats.estimatedOneRm(60.0, 15))
        assertNull(TrainingStats.estimatedOneRm(null, 5))
    }

    @Test
    fun recordsUseE1rmForLoadedAndRepsForBodyweight() {
        val sets = listOf(
            set("a", "2026-12-01", 60.0, 10), set("b", "2026-12-04", 65.0, 5),
            set("a", "2026-12-01", null, 15, pushUp), set("b", "2026-12-04", null, 18, pushUp),
        )
        val records = TrainingStats.records(sets).associateBy { it.exercise.id }
        assertEquals(RecordKind.E1RM, records.getValue(bench.id).kind)
        assertEquals(80.0, records.getValue(bench.id).value, 1e-9) // 60 × (1 + 10/30) = 80 > 65 × (1 + 5/30) ≈ 75,8
        assertEquals("a", records.getValue(bench.id).workoutId)
        assertEquals(RecordKind.REPS, records.getValue(pushUp.id).kind)
        assertEquals(18, records.getValue(pushUp.id).reps)
    }

    @Test
    fun newRecordOnlyWhenBeatingPreviousSessions() {
        val sets = listOf(set("a", "2026-12-01", 60.0, 8), set("b", "2026-12-04", 62.5, 8), set("c", "2026-12-08", 60.0, 8))
        assertTrue(TrainingStats.newRecords(sets, "a").isEmpty()) // primera vez: no es récord
        assertEquals(bench.id, TrainingStats.newRecords(sets, "b").single().exercise.id)
        assertTrue(TrainingStats.newRecords(sets, "c").isEmpty())
    }

    @Test
    fun weeklyVolumeCountsWorkingSetsFractionally() {
        val sets = listOf(
            set("a", "2026-12-14", 60.0, 8), set("a", "2026-12-14", 60.0, 8),
            set("a", "2026-12-14", 40.0, 10, type = "warmup"), // no cuenta
            set("b", "2026-12-20", 60.0, 8), // domingo: misma semana
            set("c", "2026-12-21", 60.0, 8), // lunes siguiente: otra semana
        )
        val v = TrainingStats.weeklySetsByMuscle(sets, at("2026-12-16"), zone)
        assertEquals(3.0, v.getValue(MuscleGroup.CHEST))
        assertEquals(1.5, v.getValue(MuscleGroup.TRICEPS)) // secundario: 0,5 por serie
    }

    @Test
    fun streakCountsWeeksMeetingTheWhoMinimum() {
        val starts = listOf("2026-12-01", "2026-12-03", "2026-12-08", "2026-12-10", "2026-12-15").map(::at)
        val c = TrainingStats.consistency(starts, at("2026-12-17"), zone)
        assertEquals(1, c.sessionsThisWeek)
        assertEquals(2, c.weekStreak) // la semana en curso aún no cuenta, pero no rompe la racha
        assertEquals(3, TrainingStats.consistency(starts + at("2026-12-17"), at("2026-12-17"), zone).weekStreak)
    }

    @Test
    fun exerciseHistoryHasOnePointPerWorkout() {
        val sets = listOf(set("a", "2026-12-01", 60.0, 8), set("a", "2026-12-01", 60.0, 7), set("b", "2026-12-04", 62.5, 8))
        val points = TrainingStats.exerciseHistory(sets, bench.id)
        assertEquals(listOf("a", "b"), points.map { it.workoutId })
        assertEquals(2, points.first().sets)
        assertEquals(60.0 * 15, points.first().volumeKg)
    }
}
