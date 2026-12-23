package com.gymapp.core.data.transfer

import com.gymapp.core.engine.library.BaseExerciseLibrary
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * «Exportar todos mis datos» (PLAN.md §9, derecho de acceso y portabilidad): un JSON legible
 * con todas las tablas, en el mismo formato de columnas que el servidor.
 * Sin user_id (es tuyo) y sin filas borradas. Incluye los nombres de los ejercicios usados,
 * para que el archivo se entienda sin la app.
 */
object FullExport {
    const val FORMAT = "gymapp-export"
    const val VERSION = 1

    private val json = Json { prettyPrint = true }

    fun build(tables: Map<String, List<JsonObject>>, exportedAtIso: String, appVersion: String?): String {
        val cleaned = tables.mapValues { (_, rows) ->
            rows.filter { (it["deleted_at"] ?: JsonNull) == JsonNull }.map { JsonObject(it - "user_id" - "deleted_at") }
        }
        val exerciseIds = cleaned.values.flatten()
            .mapNotNull { (it["exercise_id"] as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
            .toSortedSet()
        val root = buildJsonObject {
            put("format", FORMAT)
            put("version", VERSION)
            put("exported_at", exportedAtIso)
            put("app_version", appVersion)
            put(
                "note_es",
                "Copia de tus datos de GymApp. Los id enlazan las tablas: routine_day.routine_id → routine.id, " +
                    "routine_exercise.routine_day_id → routine_day.id, workout_set.workout_id → workout.id. " +
                    "Pesos en kg. Del cuestionario de salud solo se guarda si hubo alguna respuesta positiva (parq_flagged).",
            )
            put(
                "exercises",
                JsonArray(
                    exerciseIds.map { id ->
                        buildJsonObject {
                            put("id", id)
                            put("name_es", BaseExerciseLibrary.byUuid(id)?.nameEs)
                        }
                    },
                ),
            )
            put("tables", JsonObject(cleaned.mapValues { (_, rows) -> JsonArray(rows) }))
        }
        return json.encodeToString(JsonObject.serializer(), root)
    }
}
