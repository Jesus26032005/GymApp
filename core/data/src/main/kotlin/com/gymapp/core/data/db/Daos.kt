package com.gymapp.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Upsert suspend fun upsert(rows: List<ProfileEntity>)
    @Query("SELECT * FROM profile WHERE id IN (:ids)") suspend fun profiles(ids: List<String>): List<ProfileEntity>
    @Query("SELECT * FROM profile WHERE id = 'me'") suspend fun get(): ProfileEntity?
    @Query("SELECT * FROM profile WHERE id = 'me'") fun observe(): Flow<ProfileEntity?>
}

@Dao
interface RoutineDao {
    @Upsert suspend fun upsertRoutines(rows: List<RoutineEntity>)
    @Upsert suspend fun upsertDays(rows: List<RoutineDayEntity>)
    @Upsert suspend fun upsertExercises(rows: List<RoutineExerciseEntity>)

    @Query("SELECT * FROM routine WHERE id IN (:ids)") suspend fun routines(ids: List<String>): List<RoutineEntity>
    @Query("SELECT * FROM routine_day WHERE id IN (:ids)") suspend fun days(ids: List<String>): List<RoutineDayEntity>
    @Query("SELECT * FROM routine_exercise WHERE id IN (:ids)") suspend fun exercises(ids: List<String>): List<RoutineExerciseEntity>

    @Query("SELECT id FROM routine") suspend fun allRoutineIds(): List<String>
    @Query("SELECT * FROM routine_day") suspend fun allDays(): List<RoutineDayEntity>
    @Query("SELECT id FROM routine_day") suspend fun allDayIds(): List<String>
    @Query("SELECT id FROM routine_exercise") suspend fun allExerciseIds(): List<String>

    @Query("SELECT * FROM routine WHERE active = 1 AND deleted_at IS NULL ORDER BY updated_at DESC LIMIT 1")
    fun observeActive(): Flow<RoutineEntity?>

    @Query("SELECT * FROM routine WHERE active = 1 AND deleted_at IS NULL")
    suspend fun activeRoutines(): List<RoutineEntity>

    @Query("SELECT * FROM routine WHERE deleted_at IS NULL ORDER BY active DESC, updated_at DESC")
    fun observeRoutines(): Flow<List<RoutineEntity>>

    @Query("SELECT * FROM routine WHERE id = :id") suspend fun routine(id: String): RoutineEntity?
    @Query("SELECT * FROM routine_day WHERE id = :id") suspend fun day(id: String): RoutineDayEntity?
    @Query("SELECT * FROM routine_exercise WHERE id = :id") suspend fun exercise(id: String): RoutineExerciseEntity?

    @Query("SELECT * FROM routine_day WHERE routine_id = :routineId AND deleted_at IS NULL ORDER BY position")
    suspend fun daysOf(routineId: String): List<RoutineDayEntity>

    @Query("SELECT * FROM routine_exercise WHERE routine_day_id = :dayId AND deleted_at IS NULL ORDER BY position")
    suspend fun exercisesOf(dayId: String): List<RoutineExerciseEntity>

    @Query("SELECT * FROM routine_day WHERE id = :dayId") fun observeDay(dayId: String): Flow<RoutineDayEntity?>

    @Query("SELECT * FROM routine_exercise WHERE routine_day_id = :dayId AND deleted_at IS NULL ORDER BY position")
    fun observeDayExercises(dayId: String): Flow<List<RoutineExerciseEntity>>

    @Query("SELECT * FROM routine_day WHERE routine_id = :routineId AND deleted_at IS NULL ORDER BY position")
    fun observeDays(routineId: String): Flow<List<RoutineDayEntity>>

    @Query(
        "SELECT e.* FROM routine_exercise e JOIN routine_day d ON d.id = e.routine_day_id " +
            "WHERE d.routine_id = :routineId AND e.deleted_at IS NULL AND d.deleted_at IS NULL ORDER BY d.position, e.position",
    )
    fun observeExercises(routineId: String): Flow<List<RoutineExerciseEntity>>
}

@Dao
interface WorkoutDao {
    @Upsert suspend fun upsertWorkouts(rows: List<WorkoutEntity>)
    @Upsert suspend fun upsertSets(rows: List<WorkoutSetEntity>)

    @Query("SELECT * FROM workout WHERE id IN (:ids)") suspend fun workouts(ids: List<String>): List<WorkoutEntity>
    @Query("SELECT * FROM workout_set WHERE id IN (:ids)") suspend fun sets(ids: List<String>): List<WorkoutSetEntity>
    @Query("SELECT * FROM workout WHERE id = :id") suspend fun workout(id: String): WorkoutEntity?
    @Query("SELECT * FROM workout WHERE deleted_at IS NULL") suspend fun allWorkouts(): List<WorkoutEntity>
    @Query("SELECT * FROM workout_set WHERE deleted_at IS NULL") suspend fun allSets(): List<WorkoutSetEntity>
    @Query("SELECT id FROM workout") suspend fun allWorkoutIds(): List<String>
    @Query("SELECT id FROM workout_set") suspend fun allSetIds(): List<String>

    /** Siguiente posición libre (cuenta también las borradas para no repetir posiciones). */
    @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM workout_set WHERE workout_id = :workoutId")
    suspend fun nextSetPosition(workoutId: String): Int

    @Query("SELECT * FROM workout WHERE deleted_at IS NULL ORDER BY started_at DESC")
    fun observeWorkouts(): Flow<List<WorkoutEntity>>

    /** Entreno empezado y sin terminar (para reanudarlo). */
    @Query("SELECT * FROM workout WHERE ended_at IS NULL AND deleted_at IS NULL AND started_at > :since ORDER BY started_at DESC LIMIT 1")
    fun observeOpen(since: Long): Flow<WorkoutEntity?>

    @Query("SELECT * FROM workout WHERE id = :id") fun observeWorkout(id: String): Flow<WorkoutEntity?>

    @Query("SELECT * FROM workout_set WHERE id = :id") suspend fun set(id: String): WorkoutSetEntity?

    /** Series efectivas de la última sesión (distinta de [excludeWorkoutId]) en la que se hizo el ejercicio. */
    @Query(
        """
        SELECT s.* FROM workout_set s JOIN workout w ON w.id = s.workout_id
        WHERE s.exercise_id = :exerciseId AND s.set_type = 'working' AND s.deleted_at IS NULL AND w.deleted_at IS NULL
          AND w.id = (
            SELECT w2.id FROM workout w2 JOIN workout_set s2 ON s2.workout_id = w2.id
            WHERE s2.exercise_id = :exerciseId AND s2.deleted_at IS NULL AND w2.deleted_at IS NULL AND w2.id != :excludeWorkoutId
            ORDER BY w2.started_at DESC LIMIT 1
          )
        ORDER BY s.position
        """,
    )
    suspend fun lastSessionSets(exerciseId: String, excludeWorkoutId: String): List<WorkoutSetEntity>

    @Query("SELECT * FROM workout_set WHERE workout_id = :workoutId AND deleted_at IS NULL ORDER BY position")
    fun observeSets(workoutId: String): Flow<List<WorkoutSetEntity>>

    /** Todas las series de entrenos terminados (el historial de una persona cabe de sobra en memoria). */
    @Query(
        """
        SELECT s.*, w.started_at AS workout_started_at FROM workout_set s JOIN workout w ON w.id = s.workout_id
        WHERE s.deleted_at IS NULL AND w.deleted_at IS NULL AND w.ended_at IS NOT NULL
        ORDER BY w.started_at, s.position
        """,
    )
    fun observeFinishedSets(): Flow<List<SetWithWorkout>>

    @Query(
        """
        SELECT s.*, w.started_at AS workout_started_at FROM workout_set s JOIN workout w ON w.id = s.workout_id
        WHERE s.deleted_at IS NULL AND w.deleted_at IS NULL AND w.ended_at IS NOT NULL
        ORDER BY w.started_at, s.position
        """,
    )
    suspend fun finishedSets(): List<SetWithWorkout>
}

@Dao
interface MeasurementDao {
    @Upsert suspend fun upsert(rows: List<BodyMeasurementEntity>)
    @Query("SELECT * FROM body_measurement WHERE id IN (:ids)") suspend fun byIds(ids: List<String>): List<BodyMeasurementEntity>
    @Query("SELECT * FROM body_measurement WHERE id = :id") suspend fun get(id: String): BodyMeasurementEntity?
    @Query("SELECT id FROM body_measurement") suspend fun allIds(): List<String>

    @Query("SELECT * FROM body_measurement WHERE deleted_at IS NULL ORDER BY measured_on DESC, updated_at DESC")
    fun observeAll(): Flow<List<BodyMeasurementEntity>>

    @Query("SELECT * FROM body_measurement WHERE deleted_at IS NULL ORDER BY measured_on")
    suspend fun all(): List<BodyMeasurementEntity>
}

@Dao
interface SyncDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(rows: List<OutboxEntity>)

    @Query("SELECT * FROM outbox WHERE table_name = :table ORDER BY seq LIMIT :limit")
    suspend fun pending(table: String, limit: Int): List<OutboxEntity>

    @Query("SELECT row_id FROM outbox WHERE table_name = :table AND row_id IN (:ids)")
    suspend fun pendingIds(table: String, ids: List<String>): List<String>

    @Query("DELETE FROM outbox WHERE seq IN (:seqs)")
    suspend fun remove(seqs: List<Long>)

    @Query("SELECT COUNT(*) FROM outbox")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM sync_cursor WHERE table_name = :table")
    suspend fun cursor(table: String): SyncCursorEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCursor(cursor: SyncCursorEntity)

    @Query("DELETE FROM sync_cursor")
    suspend fun clearCursors()

    @Query("DELETE FROM sync_cursor WHERE table_name = :table")
    suspend fun clearCursor(table: String)

    @Query("DELETE FROM outbox WHERE table_name = :table")
    suspend fun dropPending(table: String)

    @Query("SELECT COUNT(*) FROM outbox")
    suspend fun pendingCount(): Int
}
