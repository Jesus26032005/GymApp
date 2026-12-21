package com.gymapp.core.engine

import com.gymapp.core.engine.library.BaseExerciseLibrary
import com.gymapp.core.engine.session.PlannedSets
import com.gymapp.core.engine.session.PreviousSet
import com.gymapp.core.engine.session.SessionCoach
import com.gymapp.core.engine.session.SuggestedSet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SessionCoachTest {
    private val bench = BaseExerciseLibrary.byId("base:bench_press")!!
    private val squat = BaseExerciseLibrary.byId("base:back_squat")!!
    private val pushUp = BaseExerciseLibrary.byId("base:push_up")!!
    private val plan = PlannedSets(sets = 3, repMin = 8, repMax = 12, targetRir = 2, restSeconds = 120)

    @Test
    fun firstTimeStartsAtTheBottomOfTheRangeWithoutWeight() {
        val s = SessionCoach.suggest(bench, plan, emptyList())
        assertEquals(List(3) { SuggestedSet(null, 8) }, s.sets)
        assertNull(s.hint)
    }

    @Test
    fun repeatsLastSessionWhenTheTopWasNotReached() {
        val prev = listOf(PreviousSet(60.0, 12, 2), PreviousSet(60.0, 10, 2), PreviousSet(60.0, 9, 1))
        val s = SessionCoach.suggest(bench, plan, prev)
        assertEquals(listOf(SuggestedSet(60.0, 12), SuggestedSet(60.0, 10), SuggestedSet(60.0, 9)), s.sets)
        assertNull(s.hint)
    }

    @Test
    fun doubleProgressionRaisesTheLoadWhenAllSetsHitTheTop() {
        val prev = List(3) { PreviousSet(60.0, 12, 2) }
        val s = SessionCoach.suggest(bench, plan, prev)
        // 60 × 1,025 = 61,5 → incremento mínimo de barra: 62,5
        assertEquals(List(3) { SuggestedSet(62.5, 8) }, s.sets)
        assertNotNull(s.hint)
    }

    @Test
    fun lowerBodyProgressesFaster() {
        assertEquals(105.0, SessionCoach.increase(100.0, squat)) // 5 %
        assertEquals(102.5, SessionCoach.increase(100.0, bench)) // 2,5 %
    }

    @Test
    fun topReachedBelowTargetRirDoesNotProgress() {
        val prev = List(3) { PreviousSet(60.0, 12, 0) } // al fallo: no se sube todavía
        assertNull(SessionCoach.suggest(bench, plan, prev).hint)
    }

    @Test
    fun bodyweightExercisesSuggestHarderVariantsInsteadOfKilos() {
        val s = SessionCoach.suggest(pushUp, plan, List(3) { PreviousSet(null, 12, 2) })
        assertNotNull(s.hint)
        assertEquals(List(3) { SuggestedSet(null, 12) }, s.sets)
    }

    @Test
    fun formatsKilosTheSpanishWay() {
        assertEquals("62,5", SessionCoach.formatKg(62.5))
        assertEquals("100", SessionCoach.formatKg(100.0))
    }
}
