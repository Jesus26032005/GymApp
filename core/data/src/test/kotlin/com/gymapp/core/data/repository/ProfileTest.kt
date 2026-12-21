package com.gymapp.core.data.repository

import com.gymapp.core.data.db.ProfileEntity
import com.gymapp.core.data.sync.MappedSyncTable
import com.gymapp.core.data.sync.ProfileMapper
import com.gymapp.core.model.BodyArea
import com.gymapp.core.model.Equipment
import com.gymapp.core.model.Experience
import com.gymapp.core.model.Goal
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProfileTest {
    private val now = Instant.parse("2026-12-17T12:00:00Z").toEpochMilli()
    private val day = 86_400_000L

    private val complete = ProfileEntity(
        birthYear = 1958, experience = "beginner", goal = "health", daysPerWeek = 3, sessionMinutes = 45,
        equipmentCodes = listOf("bodyweight", "dumbbell"), injuries = listOf("knee"),
        parqCompletedAt = now - 10 * day, parqFlagged = true, updatedAt = now,
    )

    @Test
    fun onboardingStepsInOrder() {
        assertEquals(OnboardingStep.WELCOME, null.onboardingStep(now))
        assertEquals(OnboardingStep.WELCOME, ProfileEntity(updatedAt = now).onboardingStep(now))
        assertEquals(OnboardingStep.SCREENING, complete.copy(parqCompletedAt = null).onboardingStep(now))
        assertEquals(OnboardingStep.QUESTIONNAIRE, complete.copy(goal = null).onboardingStep(now))
        assertEquals(OnboardingStep.DONE, complete.onboardingStep(now))
    }

    @Test
    fun screeningMustBeRepeatedAfterAYear() {
        assertEquals(OnboardingStep.SCREENING, complete.copy(parqCompletedAt = now - 400 * day).onboardingStep(now))
    }

    @Test
    fun profileBecomesAGeneratorRequest() {
        val r = complete.toRoutineRequest(now)!!
        assertEquals(Goal.HEALTH, r.goal)
        assertEquals(Experience.BEGINNER, r.experience)
        assertEquals(setOf(Equipment.BODYWEIGHT, Equipment.DUMBBELL), r.equipment)
        assertEquals(setOf(BodyArea.KNEE), r.injuries)
        assertEquals(68, r.age) // activa OLDER_BALANCE
        assertTrue(r.parqPositive)
        assertNull(complete.copy(goal = null).toRoutineRequest(now))
    }

    @Test
    fun profileSyncsWithTheUserIdButKeepsAFixedLocalId() = runTest {
        val json = ProfileMapper.toJson(complete, "user-123")
        assertEquals("user-123", (json["id"] as JsonPrimitive).content)
        val fromServer = JsonObject(json + ("updated_at" to JsonPrimitive("2026-12-17T12:00:00+00:00")))
        assertEquals(complete.copy(updatedAt = now), ProfileMapper.fromJson(fromServer))

        var saved: List<ProfileEntity> = emptyList()
        val table = MappedSyncTable("profile", { emptyList() }, { saved = it }, ProfileMapper::toJson, ProfileMapper::fromJson, ProfileEntity.LOCAL_ID) { it.id }
        assertEquals(ProfileEntity.LOCAL_ID, table.localId(fromServer))
        table.applyPulled(listOf(fromServer), skipIds = setOf(ProfileEntity.LOCAL_ID)) // cambios locales sin subir: no se pisa
        assertTrue(saved.isEmpty())
        table.applyPulled(listOf(fromServer), skipIds = emptySet())
        assertEquals(ProfileEntity.LOCAL_ID, saved.single().id)
    }
}
