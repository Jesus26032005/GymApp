package com.gymapp.core.data.transfer

import androidx.room.withTransaction
import com.gymapp.core.data.db.GymDatabase
import com.gymapp.core.data.db.WorkoutEntity
import com.gymapp.core.data.db.WorkoutSetEntity
import com.gymapp.core.data.repository.MeasurementRepository
import com.gymapp.core.data.sync.RoomOutboxStore
import com.gymapp.core.engine.library.BaseExerciseLibrary
import java.time.ZoneId

/** Exportación e importación de datos (PLAN.md §2 punto 11). El archivo lo elige el usuario (SAF). */
class DataTransfer(
    private val db: GymDatabase,
    private val outbox: RoomOutboxStore,
    private val requestSync: () -> Unit,
    private val measurements: MeasurementRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend fun exportWorkouts(zone: ZoneId = ZoneId.systemDefault()): String {
        val w = db.workoutDao()
        val dayNames = db.routineDao().allDays().associate { it.id to it.name }
        return WorkoutCsv.export(w.allWorkouts(), w.allSets(), dayNames, zone)
    }

    suspend fun exportMeasurements(): String = MeasurementCsv.export(measurements.all())

    /**
     * Guarda lo leído de un CSV. Ids estables: importar dos veces el mismo archivo no duplica.
     * Los entrenos importados se marcan como `manual` (no se registraron en vivo).
     */
    suspend fun importWorkouts(data: WorkoutImport): Int {
        val now = clock()
        val workouts = data.workouts.filter { it.sets.isNotEmpty() }
        val workoutRows = workouts.map {
            WorkoutEntity(
                id = it.id, routineDayId = null, source = "manual", startedAt = it.startedAt, endedAt = it.endedAt,
                readinessScore = null, notes = "Importado de ${data.format.labelEs}: ${it.title}".take(280), updatedAt = now,
            )
        }
        val setRows = workouts.flatMap { w ->
            w.sets.mapIndexed { i, s ->
                WorkoutSetEntity(
                    id = w.setId(i), workoutId = w.id, exerciseId = BaseExerciseLibrary.uuidOf(s.exercise.id), position = i,
                    setType = s.setType, weightKg = s.weightKg, reps = s.reps, rir = s.rir, rpe = s.rpe,
                    completedAt = null, updatedAt = now,
                )
            }
        }
        db.withTransaction {
            db.workoutDao().upsertWorkouts(workoutRows)
            db.workoutDao().upsertSets(setRows)
            outbox.enqueue("workout", workoutRows.map { it.id }, now)
            outbox.enqueue("workout_set", setRows.map { it.id }, now)
        }
        if (workoutRows.isNotEmpty()) requestSync()
        return workoutRows.size
    }

    /** @return (medidas importadas, filas omitidas) */
    suspend fun importMeasurements(text: String): Pair<Int, Int> {
        val (rows, skipped) = MeasurementCsv.parse(text, clock())
        measurements.upsertAll(rows)
        return rows.size to skipped
    }
}
