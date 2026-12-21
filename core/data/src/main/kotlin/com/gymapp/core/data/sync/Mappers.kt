package com.gymapp.core.data.sync

import com.gymapp.core.data.db.BodyMeasurementEntity
import com.gymapp.core.data.db.ProfileEntity
import com.gymapp.core.data.db.RoutineDayEntity
import com.gymapp.core.data.db.RoutineEntity
import com.gymapp.core.data.db.RoutineExerciseEntity
import com.gymapp.core.data.db.WorkoutEntity
import com.gymapp.core.data.db.WorkoutSetEntity
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.OffsetDateTime

/*
 * Conversión fila local ↔ JSON de PostgREST. Los nombres coinciden con supabase/migrations.
 * updated_at no se envía: lo fija Postgres (default now() y trigger set_updated_at).
 */

internal fun Long.toIso(): String = Instant.ofEpochMilli(this).toString()

/** Postgres devuelve timestamptz con desfase ("+00:00"): OffsetDateTime lo acepta en API 26. */
internal fun String.isoToMillis(): Long = OffsetDateTime.parse(this).toInstant().toEpochMilli()

private fun JsonObject.str(key: String): String = requireNotNull(this[key]).jsonPrimitive.content
private fun JsonObject.strOrNull(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
private fun JsonObject.int(key: String): Int = requireNotNull(this[key]).jsonPrimitive.intOrNull ?: error("$key no es entero")
private fun JsonObject.intOrNull(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull
private fun JsonObject.doubleOrNull(key: String): Double? = (this[key] as? JsonPrimitive)?.let { it.doubleOrNull ?: it.contentOrNull?.toDoubleOrNull() }
private fun JsonObject.bool(key: String): Boolean = (this[key] as? JsonPrimitive)?.booleanOrNull ?: false
private fun JsonObject.millis(key: String): Long = str(key).isoToMillis()
private fun JsonObject.millisOrNull(key: String): Long? = strOrNull(key)?.isoToMillis()

private fun JsonObject.strings(key: String): List<String> = (this[key] as? JsonArray)?.map { it.jsonPrimitive.content } ?: emptyList()

private fun JsonObjectBuilder.putTime(key: String, value: Long?) = put(key, value?.toIso())

object ProfileMapper {
    fun toJson(e: ProfileEntity, userId: String) = buildJsonObject {
        put("id", userId); put("display_name", e.displayName); put("birth_year", e.birthYear)
        put("experience", e.experience); put("goal", e.goal)
        put("days_per_week", e.daysPerWeek); put("session_minutes", e.sessionMinutes)
        put("equipment_codes", buildJsonArray { e.equipmentCodes.forEach { add(JsonPrimitive(it)) } })
        put("injuries", buildJsonArray { e.injuries.forEach { add(JsonPrimitive(it)) } })
        put("unit_system", e.unitSystem); putTime("parq_completed_at", e.parqCompletedAt); put("parq_flagged", e.parqFlagged)
    }

    fun fromJson(o: JsonObject) = ProfileEntity(
        id = ProfileEntity.LOCAL_ID,
        displayName = o.strOrNull("display_name"), birthYear = o.intOrNull("birth_year"),
        experience = o.strOrNull("experience"), goal = o.strOrNull("goal"),
        daysPerWeek = o.intOrNull("days_per_week"), sessionMinutes = o.intOrNull("session_minutes"),
        equipmentCodes = o.strings("equipment_codes"), injuries = o.strings("injuries"),
        unitSystem = o.strOrNull("unit_system") ?: "metric",
        parqCompletedAt = o.millisOrNull("parq_completed_at"), parqFlagged = o.bool("parq_flagged"),
        updatedAt = o.millis("updated_at"),
    )
}

object RoutineMapper {
    fun toJson(e: RoutineEntity, userId: String) = buildJsonObject {
        put("id", e.id); put("user_id", userId); put("name", e.name); put("origin", e.origin)
        put("generator_params", e.generatorParams?.let { Json.parseToJsonElement(it) } ?: JsonNull)
        put("active", e.active); putTime("deleted_at", e.deletedAt)
    }

    fun fromJson(o: JsonObject) = RoutineEntity(
        id = o.str("id"), name = o.str("name"), origin = o.str("origin"),
        generatorParams = o["generator_params"]?.takeIf { it !is JsonNull }?.toString(),
        active = o.bool("active"), updatedAt = o.millis("updated_at"), deletedAt = o.millisOrNull("deleted_at"),
    )
}

object RoutineDayMapper {
    fun toJson(e: RoutineDayEntity, userId: String) = buildJsonObject {
        put("id", e.id); put("user_id", userId); put("routine_id", e.routineId)
        put("position", e.position); put("name", e.name); putTime("deleted_at", e.deletedAt)
    }

    fun fromJson(o: JsonObject) = RoutineDayEntity(
        id = o.str("id"), routineId = o.str("routine_id"), position = o.int("position"), name = o.str("name"),
        updatedAt = o.millis("updated_at"), deletedAt = o.millisOrNull("deleted_at"),
    )
}

object RoutineExerciseMapper {
    fun toJson(e: RoutineExerciseEntity, userId: String) = buildJsonObject {
        put("id", e.id); put("user_id", userId); put("routine_day_id", e.routineDayId); put("exercise_id", e.exerciseId)
        put("position", e.position); put("sets", e.sets); put("rep_min", e.repMin); put("rep_max", e.repMax)
        put("target_rir", e.targetRir); put("rest_seconds", e.restSeconds); put("superset_group", e.supersetGroup)
        put("rule_codes", buildJsonArray { e.ruleCodes.forEach { add(JsonPrimitive(it)) } })
        putTime("deleted_at", e.deletedAt)
    }

    fun fromJson(o: JsonObject) = RoutineExerciseEntity(
        id = o.str("id"), routineDayId = o.str("routine_day_id"), exerciseId = o.str("exercise_id"),
        position = o.int("position"), sets = o.int("sets"), repMin = o.int("rep_min"), repMax = o.int("rep_max"),
        targetRir = o.intOrNull("target_rir"), restSeconds = o.intOrNull("rest_seconds"), supersetGroup = o.intOrNull("superset_group"),
        ruleCodes = o.strings("rule_codes"),
        updatedAt = o.millis("updated_at"), deletedAt = o.millisOrNull("deleted_at"),
    )
}

object WorkoutMapper {
    fun toJson(e: WorkoutEntity, userId: String) = buildJsonObject {
        put("id", e.id); put("user_id", userId); put("routine_day_id", e.routineDayId); put("source", e.source)
        putTime("started_at", e.startedAt); putTime("ended_at", e.endedAt)
        put("readiness_score", e.readinessScore); put("notes", e.notes); putTime("deleted_at", e.deletedAt)
    }

    fun fromJson(o: JsonObject) = WorkoutEntity(
        id = o.str("id"), routineDayId = o.strOrNull("routine_day_id"), source = o.strOrNull("source") ?: "live",
        startedAt = o.millis("started_at"), endedAt = o.millisOrNull("ended_at"),
        readinessScore = o.intOrNull("readiness_score"), notes = o.strOrNull("notes"),
        updatedAt = o.millis("updated_at"), deletedAt = o.millisOrNull("deleted_at"),
    )
}

object WorkoutSetMapper {
    fun toJson(e: WorkoutSetEntity, userId: String) = buildJsonObject {
        put("id", e.id); put("user_id", userId); put("workout_id", e.workoutId); put("exercise_id", e.exerciseId)
        put("position", e.position); put("set_type", e.setType); put("weight_kg", e.weightKg)
        put("reps", e.reps); put("rir", e.rir); put("rpe", e.rpe)
        putTime("completed_at", e.completedAt); putTime("deleted_at", e.deletedAt)
    }

    fun fromJson(o: JsonObject) = WorkoutSetEntity(
        id = o.str("id"), workoutId = o.str("workout_id"), exerciseId = o.str("exercise_id"),
        position = o.int("position"), setType = o.strOrNull("set_type") ?: "working",
        weightKg = o.doubleOrNull("weight_kg"), reps = o.intOrNull("reps"), rir = o.intOrNull("rir"), rpe = o.doubleOrNull("rpe"),
        completedAt = o.millisOrNull("completed_at"), updatedAt = o.millis("updated_at"), deletedAt = o.millisOrNull("deleted_at"),
    )
}

/** Tabla sincronizable a partir de funciones de lectura/escritura y un mapeador. */
object BodyMeasurementMapper {
    fun toJson(e: BodyMeasurementEntity, userId: String) = buildJsonObject {
        put("id", e.id); put("user_id", userId); put("measured_on", e.measuredOn)
        put("weight_kg", e.weightKg); put("body_fat_pct", e.bodyFatPct); put("waist_cm", e.waistCm)
        put("extra", buildJsonObject {
            e.hipCm?.let { put("hip_cm", it) }; e.chestCm?.let { put("chest_cm", it) }
            e.armCm?.let { put("arm_cm", it) }; e.thighCm?.let { put("thigh_cm", it) }
        })
        putTime("deleted_at", e.deletedAt)
    }

    fun fromJson(o: JsonObject): BodyMeasurementEntity {
        val extra = o["extra"] as? JsonObject ?: JsonObject(emptyMap())
        return BodyMeasurementEntity(
            id = o.str("id"), measuredOn = o.str("measured_on"),
            weightKg = o.doubleOrNull("weight_kg"), bodyFatPct = o.doubleOrNull("body_fat_pct"), waistCm = o.doubleOrNull("waist_cm"),
            hipCm = extra.doubleOrNull("hip_cm"), chestCm = extra.doubleOrNull("chest_cm"),
            armCm = extra.doubleOrNull("arm_cm"), thighCm = extra.doubleOrNull("thigh_cm"),
            updatedAt = o.millis("updated_at"), deletedAt = o.millisOrNull("deleted_at"),
        )
    }
}

class MappedSyncTable<E>(
    override val name: String,
    private val load: suspend (List<String>) -> List<E>,
    private val save: suspend (List<E>) -> Unit,
    private val toJson: (E, String) -> JsonObject,
    private val fromJson: (JsonObject) -> E,
    private val fixedLocalId: String? = null,
    private val enabled: () -> Boolean = { true },
    private val idOf: (E) -> String,
) : SyncTable {
    override fun isEnabled(): Boolean = enabled()

    override fun localId(row: JsonObject): String = fixedLocalId ?: super.localId(row)

    override suspend fun loadForPush(ids: List<String>, userId: String): List<JsonObject> =
        load(ids).map { toJson(it, userId) }

    override suspend fun applyPulled(rows: List<JsonObject>, skipIds: Set<String>) {
        val entities = rows.map(fromJson).filter { idOf(it) !in skipIds }
        if (entities.isNotEmpty()) save(entities)
    }
}
