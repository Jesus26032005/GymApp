package com.gymapp.core.engine

import com.gymapp.core.model.MuscleGroup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SplitSelectorTest {

    @Test
    fun everyMajorMuscleIsTrainedAtLeastTwicePerWeek() {
        for (days in SplitSelector.MIN_DAYS..SplitSelector.MAX_DAYS) {
            val freq = SplitSelector.select(days).weeklyFrequency()
            MuscleGroup.entries.filter { it.major }.forEach { m ->
                assertTrue(freq.getValue(m) >= 2, "$days días: ${m.nameEs} solo ${freq[m]}×/semana")
            }
        }
    }

    @Test
    fun numberOfDaysMatchesRequest() {
        for (days in SplitSelector.MIN_DAYS..SplitSelector.MAX_DAYS) {
            assertEquals(days, SplitSelector.select(days).days.size)
        }
    }

    @Test
    fun rejectsOutOfRangeDays() {
        assertFailsWith<IllegalArgumentException> { SplitSelector.select(1) }
        assertFailsWith<IllegalArgumentException> { SplitSelector.select(7) }
    }

    @Test
    fun splitsCiteFrequencyRule() {
        assertTrue(SplitSelector.select(4).ruleCodes.contains("FREQ_2X"))
    }
}
