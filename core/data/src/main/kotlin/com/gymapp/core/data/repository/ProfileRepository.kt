package com.gymapp.core.data.repository

import androidx.room.withTransaction
import com.gymapp.core.data.db.GymDatabase
import com.gymapp.core.data.db.ProfileEntity
import com.gymapp.core.data.sync.RoomOutboxStore
import com.gymapp.core.engine.RoutineRequest
import com.gymapp.core.engine.screening.HealthScreening
import com.gymapp.core.model.BodyArea
import com.gymapp.core.model.Equipment
import com.gymapp.core.model.Experience
import com.gymapp.core.model.Goal
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.ZoneOffset

/** Qué falta del onboarding. */
enum class OnboardingStep { WELCOME, SCREENING, QUESTIONNAIRE, DONE }

class ProfileRepository(
    private val db: GymDatabase,
    private val outbox: RoomOutboxStore,
    private val requestSync: () -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.profileDao()

    fun observe(): Flow<ProfileEntity?> = dao.observe()

    /** Resultado del cribado PAR-Q+ (sin las respuestas) y año de nacimiento. */
    suspend fun saveScreening(flagged: Boolean, birthYear: Int) = update {
        it.copy(parqFlagged = flagged, parqCompletedAt = clock(), birthYear = birthYear)
    }

    /** Respuestas del cuestionario de objetivos (PLAN.md §3.1). */
    suspend fun savePreferences(request: RoutineRequest, displayName: String? = null, unitSystem: String? = null) = update {
        it.copy(
            displayName = displayName?.trim()?.takeIf(String::isNotEmpty) ?: it.displayName,
            goal = request.goal.name.lowercase(),
            experience = request.experience.name.lowercase(),
            daysPerWeek = request.daysPerWeek,
            sessionMinutes = request.minutesPerSession,
            equipmentCodes = request.equipment.map { e -> e.code }.sorted(),
            injuries = request.injuries.map { a -> a.name.lowercase() }.sorted(),
            unitSystem = unitSystem ?: it.unitSystem,
        )
    }

    private suspend fun update(transform: (ProfileEntity) -> ProfileEntity) {
        val now = clock()
        db.withTransaction {
            val current = dao.get() ?: ProfileEntity(updatedAt = now)
            dao.upsert(listOf(transform(current).copy(updatedAt = now)))
            outbox.enqueue("profile", listOf(ProfileEntity.LOCAL_ID), now)
        }
        requestSync()
    }
}

fun ProfileEntity?.onboardingStep(now: Long = System.currentTimeMillis()): OnboardingStep = when {
    this == null || birthYear == null -> OnboardingStep.WELCOME
    HealthScreening.isExpired(parqCompletedAt?.let(Instant::ofEpochMilli), Instant.ofEpochMilli(now)) -> OnboardingStep.SCREENING
    goal == null || experience == null || daysPerWeek == null -> OnboardingStep.QUESTIONNAIRE
    else -> OnboardingStep.DONE
}

fun ProfileEntity.ageAt(now: Long = System.currentTimeMillis()): Int? =
    birthYear?.let { HealthScreening.ageIn(Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC).year, it) }

/** Perfil → petición al generador. null si falta alguna respuesta. */
fun ProfileEntity.toRoutineRequest(now: Long = System.currentTimeMillis()): RoutineRequest? {
    val goal = goal?.let { g -> Goal.entries.firstOrNull { it.name.equals(g, ignoreCase = true) } } ?: return null
    val experience = experience?.let { e -> Experience.entries.firstOrNull { it.name.equals(e, ignoreCase = true) } } ?: return null
    val days = daysPerWeek ?: return null
    return RoutineRequest(
        goal = goal,
        experience = experience,
        daysPerWeek = days,
        minutesPerSession = (sessionMinutes ?: 60).coerceIn(RoutineRequest.MIN_MINUTES, RoutineRequest.MAX_MINUTES),
        equipment = equipmentCodes.mapNotNull { c -> Equipment.entries.firstOrNull { it.code == c } }.toSet()
            .ifEmpty { Equipment.entries.toSet() },
        injuries = injuries.mapNotNull { a -> BodyArea.entries.firstOrNull { it.name.equals(a, ignoreCase = true) } }.toSet(),
        age = ageAt(now),
        parqPositive = parqFlagged,
    )
}
