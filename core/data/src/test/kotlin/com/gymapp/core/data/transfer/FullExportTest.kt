package com.gymapp.core.data.transfer

import com.gymapp.core.engine.library.BaseExerciseLibrary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class FullExportTest {
    private val squat = BaseExerciseLibrary.all.first()
    private val squatId = BaseExerciseLibrary.uuidOf(squat.id)

    private fun set(id: String, deleted: Boolean = false) = buildJsonObject {
        put("id", id); put("user_id", "u-123"); put("workout_id", "w1"); put("exercise_id", squatId)
        put("weight_kg", 60.0); put("reps", 8)
        if (deleted) put("deleted_at", "2026-12-20T10:00:00Z") else put("deleted_at", JsonNull)
    }

    private fun export(tables: Map<String, List<JsonObject>>) =
        Json.parseToJsonElement(FullExport.build(tables, "2026-12-21T10:00:00Z", "0.1.0")).jsonObject

    @Test
    fun removesOwnerAndDeletedRowsAndNamesExercises() {
        val root = export(mapOf("workout_set" to listOf(set("s1"), set("s2", deleted = true)), "routine" to emptyList()))
        assertEquals(FullExport.FORMAT, root["format"]!!.jsonPrimitive.content)
        val sets = root["tables"]!!.jsonObject["workout_set"]!!.jsonArray
        assertEquals(1, sets.size)
        val row = sets[0].jsonObject
        assertFalse("user_id" in row)
        assertFalse("deleted_at" in row)
        assertEquals("8", row["reps"]!!.jsonPrimitive.content)
        assertEquals(JsonArray(emptyList()), root["tables"]!!.jsonObject["routine"])
        val exercises = root["exercises"]!!.jsonArray
        assertEquals(squatId, exercises.single().jsonObject["id"]!!.jsonPrimitive.content)
        assertEquals(squat.nameEs, exercises.single().jsonObject["name_es"]!!.jsonPrimitive.content)
    }

    @Test
    fun ownerIdNeverAppearsAnywhere() {
        val text = FullExport.build(mapOf("workout_set" to listOf(set("s1"))), "2026-12-21T10:00:00Z", null)
        assertFalse("u-123" in text)
        assertTrue(text.contains("\n")) // legible, no en una sola línea
    }
}
