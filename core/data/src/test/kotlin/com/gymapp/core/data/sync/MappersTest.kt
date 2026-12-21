package com.gymapp.core.data.sync

import com.gymapp.core.data.db.RoutineEntity
import com.gymapp.core.data.db.RoutineExerciseEntity
import com.gymapp.core.data.db.WorkoutSetEntity
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class MappersTest {
    private val serverTime = "2026-12-17T10:15:30.123456+00:00"

    /** Simula lo que devuelve PostgREST: lo enviado + updated_at puesto por el servidor. */
    private fun JsonObject.fromServer() = JsonObject(this + ("updated_at" to JsonPrimitive(serverTime)))

    @Test
    fun parsesPostgresTimestamps() {
        assertEquals(1797502530123L, serverTime.isoToMillis())
        assertEquals(1797502530000L, "2026-12-17T10:15:30+00:00".isoToMillis())
    }

    @Test
    fun routineRoundTripsAndNeverSendsUpdatedAt() {
        val e = RoutineEntity("r1", "Full Body A/B/C", "generated", """{"goal":"health"}""", true, updatedAt = 1)
        val json = RoutineMapper.toJson(e, "u1")
        assertFalse("updated_at" in json)
        assertEquals("u1", (json["user_id"] as JsonPrimitive).content)
        assertEquals(JsonNull, json["deleted_at"])
        assertEquals(e.copy(updatedAt = serverTime.isoToMillis()), RoutineMapper.fromJson(json.fromServer()))
    }

    @Test
    fun routineExerciseKeepsRuleCodes() {
        val e = RoutineExerciseEntity(
            id = "x1", routineDayId = "d1", exerciseId = "e1", position = 0, sets = 3, repMin = 8, repMax = 12,
            targetRir = 3, restSeconds = 90, ruleCodes = listOf("LOAD_HYPERTROPHY", "REST_60_90"), updatedAt = 1, deletedAt = 5,
        )
        val back = RoutineExerciseMapper.fromJson(RoutineExerciseMapper.toJson(e, "u1").fromServer())
        assertEquals(e.copy(updatedAt = serverTime.isoToMillis(), deletedAt = back.deletedAt), back)
        assertEquals(5L, back.deletedAt)
    }

    @Test
    fun workoutSetAcceptsNumericStringsFromPostgres() {
        val e = WorkoutSetEntity(id = "s1", workoutId = "w1", exerciseId = "e1", position = 2, weightKg = 82.5, reps = 8, rir = 2, updatedAt = 1)
        val json = WorkoutSetMapper.toJson(e, "u1")
        // numeric(6,2) puede llegar como número o como texto según la configuración
        val asText = JsonObject(json + ("weight_kg" to JsonPrimitive("82.50"))).fromServer()
        assertEquals(82.5, WorkoutSetMapper.fromJson(asText).weightKg)
    }
}
