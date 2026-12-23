package com.gymapp.core.engine

import com.gymapp.core.engine.library.BaseExerciseLibrary
import com.gymapp.core.engine.session.Deload
import com.gymapp.core.engine.session.PlannedSets
import com.gymapp.core.engine.session.PlateauDetector
import com.gymapp.core.engine.session.PreviousSet
import com.gymapp.core.engine.session.TrendStatus
import com.gymapp.core.engine.stats.LoggedSet
import com.gymapp.core.evidence.EvidenceCatalog
import com.gymapp.core.model.Exercise
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PlateauTest {
    private val bench = BaseExerciseLibrary.byId("base:bench_press")!!
    private val squat = BaseExerciseLibrary.byId("base:back_squat")!!
    private val pushUp = BaseExerciseLibrary.byId("base:push_up")!!
    private val day = 24L * 60 * 60 * 1000
    private val now = 100 * day

    /** Una sesión por elemento: (kg, reps) de su mejor serie; sesiones cada 3 días hasta hoy. */
    private fun history(ex: Exercise, vararg sessions: Pair<Double?, Int>): List<LoggedSet> =
        sessions.mapIndexed { i, (kg, reps) ->
            val at = now - (sessions.size - i) * 3 * day
            LoggedSet("${ex.id}-$i", at, ex, kg, reps)
        }

    @Test
    fun progressingWhenLoadOrRepsKeepGoingUp() {
        val t = PlateauDetector.trend(bench, history(bench, 60.0 to 8, 60.0 to 9, 62.5 to 8, 62.5 to 9), now)
        assertEquals(TrendStatus.PROGRESSING, t.status)
    }

    @Test
    fun threeSessionsWithoutImprovementIsAPlateau() {
        val t = PlateauDetector.trend(bench, history(bench, 60.0 to 8, 62.5 to 8, 62.5 to 8, 62.5 to 7, 62.5 to 8), now)
        assertEquals(TrendStatus.STALLED, t.status)
        assertEquals(3, t.sessionsWithoutProgress)
        assertNotNull(PlateauDetector.hint(t))
    }

    @Test
    fun twoBadSessionsInARowIsARegression() {
        val t = PlateauDetector.trend(bench, history(bench, 60.0 to 8, 70.0 to 8, 62.5 to 6, 60.0 to 6), now)
        assertEquals(TrendStatus.REGRESSING, t.status)
    }

    @Test
    fun needsEnoughRecentSessions() {
        assertEquals(TrendStatus.NOT_ENOUGH_DATA, PlateauDetector.trend(bench, history(bench, 60.0 to 8, 60.0 to 8, 60.0 to 8), now).status)
        // Sesiones de hace más de 8 semanas no cuentan
        val old = history(bench, 60.0 to 8, 60.0 to 8, 60.0 to 8, 60.0 to 8).map { it.copy(workoutStartedAt = it.workoutStartedAt - 60 * day) }
        assertEquals(TrendStatus.NOT_ENOUGH_DATA, PlateauDetector.trend(bench, old, now).status)
    }

    @Test
    fun bodyweightUsesReps() {
        val t = PlateauDetector.trend(pushUp, history(pushUp, null to 10, null to 12, null to 12, null to 12, null to 11), now)
        assertEquals(TrendStatus.STALLED, t.status)
    }

    @Test
    fun deloadOnlyWhenSeveralExercisesStall() {
        val stalledBench = history(bench, 60.0 to 8, 62.5 to 8, 62.5 to 8, 62.5 to 8, 62.5 to 8)
        val stalledSquat = history(squat, 80.0 to 6, 85.0 to 6, 85.0 to 6, 85.0 to 5, 85.0 to 6)
        val fine = history(pushUp, null to 10, null to 11, null to 12, null to 13)
        assertNull(PlateauDetector.deloadAdvice(PlateauDetector.trends(stalledBench + fine, now)))
        val advice = assertNotNull(PlateauDetector.deloadAdvice(PlateauDetector.trends(stalledBench + stalledSquat + fine, now)))
        assertEquals(2, advice.stalled.size)
        assertEquals(EvidenceCatalog.DELOAD_4_8, advice.ruleCode)
    }

    @Test
    fun deloadHalvesSetsAndLightensLoad() {
        val plan = PlannedSets(sets = 3, repMin = 8, repMax = 12, targetRir = 2, restSeconds = 90)
        assertEquals(PlannedSets(2, 8, 12, 4, 90), Deload.plan(plan))
        assertEquals(1, Deload.plan(plan.copy(sets = 1)).sets)
        assertEquals(4, Deload.plan(plan.copy(targetRir = 3)).targetRir) // la sesión ofrece RIR 0–4
        val s = Deload.suggestion(bench, plan, listOf(PreviousSet(100.0, 10, 2), PreviousSet(100.0, 9, 1)))
        assertEquals(2, s.sets.size)
        assertEquals(90.0, s.sets.first().weightKg)
        assertEquals(8, s.sets.first().reps)
        assertNull(Deload.suggestion(pushUp, plan, listOf(PreviousSet(null, 15, 2))).sets.first().weightKg)
    }
}
