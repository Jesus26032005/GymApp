package com.gymapp.core.engine

import com.gymapp.core.engine.readiness.Readiness
import com.gymapp.core.engine.readiness.RecoveryInput
import com.gymapp.core.evidence.EvidenceCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReadinessTest {
    private val hrvBase = List(14) { if (it % 2 == 0) 55.0 else 65.0 }
    private val rhrBase = List(14) { 58.0 }

    @Test
    fun nothingToSayWithoutData() {
        assertNull(Readiness.compute(RecoveryInput(null, null, restingHr = null)))
    }

    @Test
    fun goodNightMeansNormalTraining() {
        val r = Readiness.compute(RecoveryInput(sleepMinutes = 8 * 60, hrvMs = 62.0, hrvHistoryMs = hrvBase, restingHr = 57.0, restingHrHistory = rhrBase))!!
        assertEquals(100, r.score)
        assertEquals(0.0, r.volumeReduction)
        assertEquals(listOf(EvidenceCatalog.READINESS_SLEEP, EvidenceCatalog.READINESS_HRV), r.ruleCodes)
    }

    @Test
    fun shortSleepAloneLowersTheScore() {
        val r = Readiness.compute(RecoveryInput(sleepMinutes = 5 * 60, hrvMs = null, restingHr = null))!!
        assertEquals(40, r.score) // 5 h → 10 + 1/3 × 90
        assertEquals(Readiness.MILD_REDUCTION, r.volumeReduction)
        assertEquals("5 h 0 min", r.parts.single().detailEs)
    }

    @Test
    fun badNightLowHrvAndHighPulseCutVolumeMore() {
        val r = Readiness.compute(RecoveryInput(sleepMinutes = 4 * 60 + 30, hrvMs = 35.0, hrvHistoryMs = hrvBase, restingHr = 66.0, restingHrHistory = rhrBase))!!
        assertTrue(r.score < Readiness.LOW_BELOW, "score ${r.score}")
        assertEquals(Readiness.LOW_REDUCTION, r.volumeReduction)
        assertEquals(3, r.parts.size)
        assertEquals("66 lpm (8 lpm por encima de tu media)", r.parts.last().detailEs)
        assertTrue(r.parts[1].detailEs.endsWith("por debajo de tu media)"), r.parts[1].detailEs)
    }

    @Test
    fun baselineNeedsAWeekOfData() {
        val r = Readiness.compute(RecoveryInput(sleepMinutes = 7 * 60, hrvMs = 20.0, hrvHistoryMs = hrvBase.take(6), restingHr = 80.0, restingHrHistory = rhrBase.take(6)))!!
        assertEquals(1, r.parts.size) // solo el sueño: sin una semana de historial no se compara
        assertEquals(100, r.score)
    }

    @Test
    fun setsAreReducedButNeverToZero() {
        assertEquals(3, Readiness.sets(3, 0.0))
        assertEquals(3, Readiness.sets(4, 0.2))
        assertEquals(2, Readiness.sets(3, 0.3))
        assertEquals(1, Readiness.sets(1, 0.3))
        assertEquals(4, Readiness.sets(5, 0.2))
    }
}
