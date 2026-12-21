package com.gymapp.core.data.repository

import androidx.room.withTransaction
import com.gymapp.core.data.db.GymDatabase
import com.gymapp.core.data.db.RoutineDayEntity
import com.gymapp.core.data.db.RoutineEntity
import com.gymapp.core.data.db.RoutineExerciseEntity
import com.gymapp.core.data.sync.RoomOutboxStore
import com.gymapp.core.engine.GeneratedRoutine
import com.gymapp.core.engine.RoutineRequest
import com.gymapp.core.engine.library.BaseExerciseLibrary
import com.gymapp.core.model.Exercise
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

/** Ejercicio de un día guardado, con el ejercicio del catálogo resuelto (null si no está en el catálogo local). */
data class SavedRoutineExercise(val row: RoutineExerciseEntity, val exercise: Exercise?)

data class SavedRoutineDay(val day: RoutineDayEntity, val exercises: List<SavedRoutineExercise>)

data class SavedRoutine(val routine: RoutineEntity, val days: List<SavedRoutineDay>)

class RoutineRepository(
    private val db: GymDatabase,
    private val outbox: RoomOutboxStore,
    private val requestSync: () -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.routineDao()

    /**
     * Guarda una rutina generada como la rutina activa (la anterior queda inactiva, no se borra).
     * Todo en una transacción junto con el outbox: o se guarda y se encola todo, o nada.
     */
    suspend fun saveGenerated(generated: GeneratedRoutine, name: String = generated.split.name, origin: String = "generated"): String {
        val now = clock()
        val routineId = UUID.randomUUID().toString()
        val routine = RoutineEntity(
            id = routineId,
            name = name,
            origin = origin,
            generatorParams = generated.request.toJson(),
            active = true,
            updatedAt = now,
        )
        val days = mutableListOf<RoutineDayEntity>()
        val exercises = mutableListOf<RoutineExerciseEntity>()
        generated.days.forEachIndexed { dayIndex, day ->
            val dayId = UUID.randomUUID().toString()
            days += RoutineDayEntity(dayId, routineId, dayIndex, day.template.name, now)
            day.exercises.forEachIndexed { position, item ->
                val p = item.prescription
                exercises += RoutineExerciseEntity(
                    id = UUID.randomUUID().toString(),
                    routineDayId = dayId,
                    exerciseId = BaseExerciseLibrary.uuidOf(item.exercise.id),
                    position = position,
                    sets = item.sets,
                    repMin = p.reps.first,
                    repMax = p.reps.last,
                    // La tabla guarda un solo RIR objetivo: el extremo más conservador del rango
                    targetRir = p.rir.last.coerceIn(0, 5),
                    restSeconds = p.restSeconds,
                    ruleCodes = p.ruleCodes.distinct(),
                    updatedAt = now,
                )
            }
        }

        db.withTransaction {
            val previous = dao.activeRoutines().map { it.copy(active = false, updatedAt = now) }
            dao.upsertRoutines(previous + routine)
            dao.upsertDays(days)
            dao.upsertExercises(exercises)
            outbox.enqueue("routine", previous.map { it.id } + routineId, now)
            outbox.enqueue("routine_day", days.map { it.id }, now)
            outbox.enqueue("routine_exercise", exercises.map { it.id }, now)
        }
        requestSync()
        return routineId
    }

    // ---------------------------------------------------------------- Rutinas manuales y edición

    fun observeRoutines(): Flow<List<RoutineEntity>> = dao.observeRoutines()

    /** Rutina vacía creada a mano, con [dayNames] días; pasa a ser la activa. */
    suspend fun createManual(name: String, dayNames: List<String>): String {
        val now = clock()
        val routine = RoutineEntity(UUID.randomUUID().toString(), name.ifBlank { "Mi rutina" }, "manual", null, active = true, updatedAt = now)
        val days = dayNames.mapIndexed { i, n -> RoutineDayEntity(UUID.randomUUID().toString(), routine.id, i, n, now) }
        write(now) {
            val previous = dao.activeRoutines().map { it.copy(active = false, updatedAt = now) }
            dao.upsertRoutines(previous + routine)
            dao.upsertDays(days)
            Changes(routines = previous.map { it.id } + routine.id, days = days.map { it.id })
        }
        return routine.id
    }

    suspend fun activate(routineId: String) {
        val now = clock()
        write(now) {
            val target = dao.routine(routineId) ?: return@write Changes()
            val previous = dao.activeRoutines().filter { it.id != routineId }.map { it.copy(active = false, updatedAt = now) }
            dao.upsertRoutines(previous + target.copy(active = true, updatedAt = now))
            Changes(routines = previous.map { it.id } + routineId)
        }
    }

    /** Borrado lógico; los entrenos que la usaron conservan su historial. */
    suspend fun deleteRoutine(routineId: String) {
        val now = clock()
        write(now) {
            val r = dao.routine(routineId) ?: return@write Changes()
            dao.upsertRoutines(listOf(r.copy(active = false, deletedAt = now, updatedAt = now)))
            Changes(routines = listOf(routineId))
        }
    }

    suspend fun renameRoutine(routineId: String, name: String) {
        if (name.isBlank()) return
        val now = clock()
        write(now) {
            val r = dao.routine(routineId) ?: return@write Changes()
            dao.upsertRoutines(listOf(r.copy(name = name.trim(), updatedAt = now)))
            Changes(routines = listOf(routineId))
        }
    }

    suspend fun addDay(routineId: String, name: String): String {
        val now = clock()
        val id = UUID.randomUUID().toString()
        write(now) {
            val position = (dao.daysOf(routineId).maxOfOrNull { it.position } ?: -1) + 1
            dao.upsertDays(listOf(RoutineDayEntity(id, routineId, position, name.ifBlank { "Día ${position + 1}" }, now)))
            Changes(days = listOf(id))
        }
        return id
    }

    suspend fun renameDay(dayId: String, name: String) {
        if (name.isBlank()) return
        val now = clock()
        write(now) {
            val d = dao.day(dayId) ?: return@write Changes()
            dao.upsertDays(listOf(d.copy(name = name.trim(), updatedAt = now)))
            Changes(days = listOf(dayId))
        }
    }

    suspend fun removeDay(dayId: String) {
        val now = clock()
        write(now) {
            val d = dao.day(dayId) ?: return@write Changes()
            val rows = dao.exercisesOf(dayId).map { it.copy(deletedAt = now, updatedAt = now) }
            dao.upsertDays(listOf(d.copy(deletedAt = now, updatedAt = now)))
            dao.upsertExercises(rows)
            Changes(days = listOf(dayId), exercises = rows.map { it.id })
        }
    }

    /** Añade un ejercicio al final del día con la prescripción indicada (normalmente la del motor). */
    suspend fun addExercise(
        dayId: String,
        exercise: Exercise,
        sets: Int,
        reps: IntRange,
        targetRir: Int?,
        restSeconds: Int,
        ruleCodes: List<String>,
    ): String {
        val now = clock()
        val id = UUID.randomUUID().toString()
        write(now) {
            val position = (dao.exercisesOf(dayId).maxOfOrNull { it.position } ?: -1) + 1
            dao.upsertExercises(
                listOf(
                    RoutineExerciseEntity(
                        id = id, routineDayId = dayId, exerciseId = BaseExerciseLibrary.uuidOf(exercise.id), position = position,
                        sets = sets, repMin = reps.first, repMax = reps.last, targetRir = targetRir, restSeconds = restSeconds,
                        ruleCodes = ruleCodes.distinct(), updatedAt = now,
                    ),
                ),
            )
            Changes(exercises = listOf(id))
        }
        return id
    }

    /** Cambia series, repeticiones, RIR o descanso (valores ya validados por quien llama). */
    suspend fun updateExercise(row: RoutineExerciseEntity) {
        require(row.sets in 1..10 && row.repMin in 1..row.repMax && (row.targetRir ?: 0) in 0..5)
        val now = clock()
        write(now) {
            dao.upsertExercises(listOf(row.copy(updatedAt = now)))
            Changes(exercises = listOf(row.id))
        }
    }

    /** Sustituye el ejercicio conservando series, repeticiones y descanso. */
    suspend fun replaceExercise(rowId: String, exercise: Exercise) {
        val now = clock()
        write(now) {
            val row = dao.exercise(rowId) ?: return@write Changes()
            dao.upsertExercises(listOf(row.copy(exerciseId = BaseExerciseLibrary.uuidOf(exercise.id), updatedAt = now)))
            Changes(exercises = listOf(rowId))
        }
    }

    suspend fun removeExercise(rowId: String) {
        val now = clock()
        write(now) {
            val row = dao.exercise(rowId) ?: return@write Changes()
            dao.upsertExercises(listOf(row.copy(deletedAt = now, updatedAt = now)))
            Changes(exercises = listOf(rowId))
        }
    }

    /** Sube (-1) o baja (+1) un ejercicio dentro de su día; renumera las posiciones del día. */
    suspend fun moveExercise(rowId: String, delta: Int) {
        val now = clock()
        write(now) {
            val row = dao.exercise(rowId) ?: return@write Changes()
            val rows = dao.exercisesOf(row.routineDayId).toMutableList()
            val from = rows.indexOfFirst { it.id == rowId }
            val to = (from + delta).coerceIn(0, rows.lastIndex)
            if (from < 0 || from == to) return@write Changes()
            rows.add(to, rows.removeAt(from))
            val changed = rows.mapIndexedNotNull { i, r -> if (r.position != i) r.copy(position = i, updatedAt = now) else null }
            dao.upsertExercises(changed)
            Changes(exercises = changed.map { it.id })
        }
    }

    private data class Changes(
        val routines: List<String> = emptyList(),
        val days: List<String> = emptyList(),
        val exercises: List<String> = emptyList(),
    )

    /** Escribe y encola en el outbox en una sola transacción; luego pide sincronizar. */
    private suspend fun write(now: Long, block: suspend () -> Changes) {
        var changed = false
        db.withTransaction {
            val c = block()
            if (c.routines.isNotEmpty()) outbox.enqueue("routine", c.routines, now)
            if (c.days.isNotEmpty()) outbox.enqueue("routine_day", c.days, now)
            if (c.exercises.isNotEmpty()) outbox.enqueue("routine_exercise", c.exercises, now)
            changed = c != Changes()
        }
        if (changed) requestSync()
    }

    /** Un día concreto con sus ejercicios (también de rutinas ya inactivas, para entrenos antiguos). */
    fun observeDay(dayId: String): Flow<SavedRoutineDay?> =
        combine(dao.observeDay(dayId), dao.observeDayExercises(dayId)) { day, rows ->
            day?.let { d -> SavedRoutineDay(d, rows.map { SavedRoutineExercise(it, BaseExerciseLibrary.byUuid(it.exerciseId)) }) }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeActive(): Flow<SavedRoutine?> = dao.observeActive().flatMapLatest { routine ->
        if (routine == null) {
            flowOf(null)
        } else {
            combine(dao.observeDays(routine.id), dao.observeExercises(routine.id)) { days, rows ->
                val byDay = rows.groupBy { it.routineDayId }
                SavedRoutine(
                    routine,
                    days.map { d ->
                        SavedRoutineDay(d, byDay[d.id].orEmpty().map { SavedRoutineExercise(it, BaseExerciseLibrary.byUuid(it.exerciseId)) })
                    },
                )
            }
        }
    }
}

/** Respuestas del cuestionario → generator_params (permite regenerar con los mismos datos). */
internal fun RoutineRequest.toJson(): String = buildJsonObject {
    put("goal", goal.name.lowercase())
    put("experience", experience.name.lowercase())
    put("days_per_week", daysPerWeek)
    put("minutes_per_session", minutesPerSession)
    put("equipment", buildJsonArray { equipment.forEach { add(JsonPrimitive(it.code)) } })
    put("injuries", buildJsonArray { injuries.forEach { add(JsonPrimitive(it.name.lowercase())) } })
    put("age", age)
    put("parq_positive", parqPositive)
    put("excluded_exercise_ids", buildJsonArray { excludedExerciseIds.forEach { add(JsonPrimitive(it)) } })
}.toString()
