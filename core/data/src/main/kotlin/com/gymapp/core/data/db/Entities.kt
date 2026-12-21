package com.gymapp.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * Tablas locales: espejo de las de Supabase (supabase/migrations) sin user_id, que se añade
 * al subir. Fechas en epoch ms. Borrado lógico con deleted_at para que el borrado se sincronice.
 * Sin claves foráneas en Room: las filas pueden llegar del servidor en cualquier orden.
 */

/**
 * Perfil del usuario (una sola fila local con id [ProfileEntity.LOCAL_ID]; en Supabase su id es el del usuario).
 * Del PAR-Q+ solo se guardan el resultado y la fecha, no las respuestas.
 */
@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: String = LOCAL_ID,
    @ColumnInfo(name = "display_name") val displayName: String? = null,
    @ColumnInfo(name = "birth_year") val birthYear: Int? = null,
    /** none | beginner | intermediate | advanced */
    val experience: String? = null,
    /** health | hypertrophy | strength | fat_loss | power */
    val goal: String? = null,
    @ColumnInfo(name = "days_per_week") val daysPerWeek: Int? = null,
    @ColumnInfo(name = "session_minutes") val sessionMinutes: Int? = null,
    @ColumnInfo(name = "equipment_codes") val equipmentCodes: List<String> = emptyList(),
    val injuries: List<String> = emptyList(),
    /** metric | imperial */
    @ColumnInfo(name = "unit_system") val unitSystem: String = "metric",
    @ColumnInfo(name = "parq_completed_at") val parqCompletedAt: Long? = null,
    @ColumnInfo(name = "parq_flagged") val parqFlagged: Boolean = false,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
) {
    companion object {
        const val LOCAL_ID = "me"
    }
}

@Entity(tableName = "routine")
data class RoutineEntity(
    @PrimaryKey val id: String,
    val name: String,
    /** generated | template | manual */
    val origin: String,
    /** Respuestas del cuestionario en JSON (columna jsonb generator_params). */
    @ColumnInfo(name = "generator_params") val generatorParams: String?,
    val active: Boolean,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
)

@Entity(tableName = "routine_day", indices = [Index("routine_id")])
data class RoutineDayEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "routine_id") val routineId: String,
    val position: Int,
    val name: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
)

@Entity(tableName = "routine_exercise", indices = [Index("routine_day_id")])
data class RoutineExerciseEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "routine_day_id") val routineDayId: String,
    /** UUID de public.exercise (para el catálogo base: BaseExerciseLibrary.uuidOf). */
    @ColumnInfo(name = "exercise_id") val exerciseId: String,
    val position: Int,
    val sets: Int,
    @ColumnInfo(name = "rep_min") val repMin: Int,
    @ColumnInfo(name = "rep_max") val repMax: Int,
    @ColumnInfo(name = "target_rir") val targetRir: Int?,
    @ColumnInfo(name = "rest_seconds") val restSeconds: Int?,
    @ColumnInfo(name = "superset_group") val supersetGroup: Int? = null,
    @ColumnInfo(name = "rule_codes") val ruleCodes: List<String> = emptyList(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
)

@Entity(tableName = "workout", indices = [Index("started_at")])
data class WorkoutEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "routine_day_id") val routineDayId: String?,
    /** live | manual (manual = anotado después: comprobante nivel 0) */
    val source: String = "live",
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "ended_at") val endedAt: Long? = null,
    @ColumnInfo(name = "readiness_score") val readinessScore: Int? = null,
    val notes: String? = null,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
)

@Entity(tableName = "workout_set", indices = [Index("workout_id"), Index("exercise_id")])
data class WorkoutSetEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "workout_id") val workoutId: String,
    @ColumnInfo(name = "exercise_id") val exerciseId: String,
    val position: Int,
    /** warmup | working | drop | failure */
    @ColumnInfo(name = "set_type") val setType: String = "working",
    @ColumnInfo(name = "weight_kg") val weightKg: Double? = null,
    val reps: Int? = null,
    val rir: Int? = null,
    val rpe: Double? = null,
    @ColumnInfo(name = "completed_at") val completedAt: Long? = null,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
)

/**
 * Cambio local pendiente de subir. Una fila por (tabla, id): volver a encolar la reemplaza
 * con un [seq] nuevo, así un cambio hecho durante la subida no se pierde al limpiar la cola.
 */
@Entity(tableName = "outbox", indices = [Index(value = ["table_name", "row_id"], unique = true)])
data class OutboxEntity(
    @PrimaryKey(autoGenerate = true) val seq: Long = 0,
    @ColumnInfo(name = "table_name") val tableName: String,
    @ColumnInfo(name = "row_id") val rowId: String,
    @ColumnInfo(name = "enqueued_at") val enqueuedAt: Long,
)

/** Hasta dónde se ha descargado cada tabla: (updated_at, id) del servidor, tal cual los devolvió. */
@Entity(tableName = "sync_cursor")
data class SyncCursorEntity(
    @PrimaryKey @ColumnInfo(name = "table_name") val tableName: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String,
    @ColumnInfo(name = "last_id") val lastId: String,
)

/** Serie con la hora de inicio de su entreno (consulta de historial; no es una tabla). */
data class SetWithWorkout(
    @Embedded val set: WorkoutSetEntity,
    @ColumnInfo(name = "workout_started_at") val workoutStartedAt: Long,
)

/**
 * Medidas corporales (public.body_measurement). Solo locales salvo que el usuario active su
 * sincronización (PLAN.md §2, punto 9). Perímetros extra (cadera, pecho, brazo, muslo) van en `extra`.
 */
@Entity(tableName = "body_measurement", indices = [Index("measured_on")])
data class BodyMeasurementEntity(
    @PrimaryKey val id: String,
    /** Fecha local ISO (yyyy-MM-dd): ordena bien como texto. */
    @ColumnInfo(name = "measured_on") val measuredOn: String,
    @ColumnInfo(name = "weight_kg") val weightKg: Double? = null,
    @ColumnInfo(name = "body_fat_pct") val bodyFatPct: Double? = null,
    @ColumnInfo(name = "waist_cm") val waistCm: Double? = null,
    @ColumnInfo(name = "hip_cm") val hipCm: Double? = null,
    @ColumnInfo(name = "chest_cm") val chestCm: Double? = null,
    @ColumnInfo(name = "arm_cm") val armCm: Double? = null,
    @ColumnInfo(name = "thigh_cm") val thighCm: Double? = null,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
)
