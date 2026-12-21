package com.gymapp.core.updater

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UpdatePolicyTest {
    private val sha = "a".repeat(64)
    private fun release(code: Long = 200, min: Long = 1, url: String = "https://github.com/x/y/releases/download/v0.2.0/gymapp-0.2.0.apk", hash: String = sha) =
        ReleaseInfo(code, "0.2.0", min, url, hash, "Novedades")

    @Test
    fun newerReleaseIsOfferedAndOlderOrEqualIsNot() {
        assertEquals(UpdateDecision.Available(release(), mandatory = false), UpdatePolicy.decide(100, release()))
        assertEquals(UpdateDecision.None, UpdatePolicy.decide(200, release()))
        assertEquals(UpdateDecision.None, UpdatePolicy.decide(300, release()))
        assertEquals(UpdateDecision.None, UpdatePolicy.decide(100, null))
    }

    @Test
    fun belowMinimumSupportedIsMandatory() {
        val decision = UpdatePolicy.decide(100, release(min = 150)) as UpdateDecision.Available
        assertTrue(decision.mandatory)
        assertFalse((UpdatePolicy.decide(150, release(min = 150)) as UpdateDecision.Available).mandatory)
    }

    @Test
    fun malformedReleasesAreIgnored() {
        // http, hash en mayúsculas o corto, mínimo por encima de la propia versión
        listOf(
            release(url = "http://github.com/a.apk"),
            release(url = "ftp://x/a.apk"),
            release(hash = sha.uppercase()),
            release(hash = "abc"),
            release(min = 300),
            release(min = 0),
        ).forEach { assertEquals(UpdateDecision.None, UpdatePolicy.decide(100, it), it.toString()) }
    }

    @Test
    fun localHttpOnlyWhenAllowedAndOnlyForLocalHosts() {
        val local = release(url = "http://10.0.2.2:8000/gymapp.apk")
        assertEquals(UpdateDecision.None, UpdatePolicy.decide(100, local))
        assertTrue(UpdatePolicy.decide(100, local, allowLocalHttp = true) is UpdateDecision.Available)
        assertEquals(UpdateDecision.None, UpdatePolicy.decide(100, release(url = "http://evil.example/a.apk"), allowLocalHttp = true))
        assertEquals(UpdateDecision.None, UpdatePolicy.decide(100, release(url = "http://10.0.2.2.evil.example/a.apk"), allowLocalHttp = true))
    }

    @Test
    fun laterIsRespectedForADayUnlessMandatory() {
        val optional = UpdateDecision.Available(release(), mandatory = false)
        val day = UpdatePolicy.REMIND_AFTER_MS
        assertTrue(UpdatePolicy.shouldPrompt(optional, dismissedCode = -1, dismissedAtMs = 0, nowMs = 10))
        assertFalse(UpdatePolicy.shouldPrompt(optional, dismissedCode = 200, dismissedAtMs = 1_000, nowMs = 1_000 + day - 1))
        assertTrue(UpdatePolicy.shouldPrompt(optional, dismissedCode = 200, dismissedAtMs = 1_000, nowMs = 1_000 + day))
        assertTrue(UpdatePolicy.shouldPrompt(optional, dismissedCode = 199, dismissedAtMs = 1_000, nowMs = 1_001))
        assertTrue(UpdatePolicy.shouldPrompt(optional.copy(mandatory = true), dismissedCode = 200, dismissedAtMs = 1_000, nowMs = 1_001))
    }
}
