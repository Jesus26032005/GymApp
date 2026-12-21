package com.gymapp.core.engine

import com.gymapp.core.engine.screening.HealthScreening
import com.gymapp.core.engine.screening.HealthScreening.Result
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HealthScreeningTest {
    private val allNo = HealthScreening.questions.associate { it.id to false }

    @Test
    fun coversTheSevenGeneralParqTopics() {
        assertEquals(7, HealthScreening.questions.size)
        assertEquals(7, HealthScreening.questions.map { it.id }.toSet().size)
    }

    @Test
    fun allNoIsClear() {
        assertEquals(Result.Clear, HealthScreening.evaluate(allNo, age = 30))
    }

    @Test
    fun anyYesAsksForAProfessional() {
        val r = HealthScreening.evaluate(allNo + ("medication" to true), age = 30)
        assertEquals(Result.SeeProfessional(listOf("medication")), r)
    }

    @Test
    fun underMinimumAgeIsRejected() {
        assertEquals(Result.TooYoung, HealthScreening.evaluate(allNo, age = 15))
    }

    @Test
    fun everyQuestionMustBeAnswered() {
        assertFailsWith<IllegalArgumentException> { HealthScreening.evaluate(mapOf("heart" to false), age = 30) }
    }

    @Test
    fun expiresAfterAYear() {
        val now = Instant.parse("2026-12-17T00:00:00Z")
        assertTrue(HealthScreening.isExpired(null, now))
        assertFalse(HealthScreening.isExpired(now - Duration.ofDays(300), now))
        assertTrue(HealthScreening.isExpired(now - Duration.ofDays(366), now))
    }
}
