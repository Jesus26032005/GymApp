package com.gymapp.core.data.repository

import androidx.room.withTransaction
import com.gymapp.core.data.db.GymDatabase
import com.gymapp.core.data.db.WorkoutEntity
import com.gymapp.core.data.db.SetWithWorkout
import com.gymapp.core.data.db.WorkoutSetEntity
import com.gymapp.core.engine.library.BaseExerciseLibrary
import com.gymapp.core.engine.stats.LoggedSet
import com.gymapp.core.data.sync.RoomOutboxStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Registro de entrenos. Base para la sesión en vivo (siguiente paso de la Fase 1):
 * cada escritura se guarda en Room y se encola para sincronizar.
 */
class WorkoutRepository(
    private val db: GymDatabase,
    private val outbox: RoomOutboxStore,
    private val requestSync: () -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.workoutDao()

    companion object {
        const val OPEN_WINDOW_MS = 12 * 60 * 60 * 1000L
    }

    /** [readinessScore]: puntuación de recuperación del día (0–100), si hay Health Connect. */
    suspend fun start(routineDayId: String?, readinessScore: Int? = null): String {
        val now = clock()
        val workout = WorkoutEntity(
            id = UUID.randomUUID().toString(), routineDayId = routineDayId, startedAt = now, updatedAt = now,
            readinessScore = readinessScore?.coerceIn(0, 100),
        )
        db.withTransaction {
            dao.upsertWorkouts(listOf(workout))
            outbox.enqueue("workout", listOf(workout.id), now)
        }
        requestSync()
        return workout.id
    }

    suspend fun logSet(
        workoutId: String,
        exerciseUuid: String,
        weightKg: Double?,
        reps: Int?,
        rir: Int?,
        setType: String = "working",
    ): String {
        val now = clock()
        val id = UUID.randomUUID().toString()
        db.withTransaction {
            val set = WorkoutSetEntity(
                id = id, workoutId = workoutId, exerciseId = exerciseUuid, position = dao.nextSetPosition(workoutId),
                setType = setType, weightKg = weightKg, reps = reps, rir = rir, completedAt = now, updatedAt = now,
            )
            dao.upsertSets(listOf(set))
            outbox.enqueue("workout_set", listOf(id), now)
        }
        requestSync()
        return id
    }

    suspend fun finish(workoutId: String) {
        val now = clock()
        db.withTransaction {
            val workout = dao.workout(workoutId) ?: return@withTransaction
            dao.upsertWorkouts(listOf(workout.copy(endedAt = now, updatedAt = now)))
            outbox.enqueue("workout", listOf(workoutId), now)
        }
        requestSync()
    }

    /** Borrado lógico (deshacer una serie mal anotada); también se sincroniza. */
    suspend fun deleteSet(setId: String) {
        val now = clock()
        db.withTransaction {
            val set = dao.set(setId) ?: return@withTransaction
            dao.upsertSets(listOf(set.copy(deletedAt = now, updatedAt = now)))
            outbox.enqueue("workout_set", listOf(setId), now)
        }
        requestSync()
    }

    /** Descarta un entreno empezado por error. */
    suspend fun discard(workoutId: String) {
        val now = clock()
        db.withTransaction {
            val workout = dao.workout(workoutId) ?: return@withTransaction
            dao.upsertWorkouts(listOf(workout.copy(deletedAt = now, updatedAt = now)))
            outbox.enqueue("workout", listOf(workoutId), now)
        }
        requestSync()
    }

    suspend fun lastSessionSets(exerciseUuid: String, currentWorkoutId: String): List<WorkoutSetEntity> =
        dao.lastSessionSets(exerciseUuid, currentWorkoutId)

    /** Entreno abierto en las últimas [OPEN_WINDOW_MS] (uno más antiguo se da por abandonado). */
    fun observeOpen(): Flow<WorkoutEntity?> = dao.observeOpen(clock() - OPEN_WINDOW_MS)

    fun observeWorkout(id: String): Flow<WorkoutEntity?> = dao.observeWorkout(id)

    fun observeHistory(): Flow<List<WorkoutEntity>> = dao.observeWorkouts()

    /** Historial listo para TrainingStats (ignora ejercicios que no estén en el catálogo base). */
    fun observeLoggedSets(): Flow<List<LoggedSet>> = dao.observeFinishedSets().map { rows -> rows.toLogged() }

    suspend fun loggedSets(): List<LoggedSet> = dao.finishedSets().toLogged()

    private fun List<SetWithWorkout>.toLogged(): List<LoggedSet> = mapNotNull { row ->
        val exercise = BaseExerciseLibrary.byUuid(row.set.exerciseId) ?: return@mapNotNull null
        LoggedSet(row.set.workoutId, row.workoutStartedAt, exercise, row.set.weightKg, row.set.reps, row.set.setType)
    }

    fun observeSets(workoutId: String): Flow<List<WorkoutSetEntity>> = dao.observeSets(workoutId)
}
