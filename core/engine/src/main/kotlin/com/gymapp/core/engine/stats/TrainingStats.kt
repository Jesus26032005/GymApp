package com.gymapp.core.engine.stats

import com.gymapp.core.engine.FractionalVolume
import com.gymapp.core.engine.PlannedExercise
import com.gymapp.core.model.Equipment
import com.gymapp.core.model.Exercise
import com.gymapp.core.model.MuscleGroup
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Serie registrada, ya enlazada con su ejercicio y la fecha del entreno. */
data class LoggedSet(
    val workoutId: String,
    val workoutStartedAt: Long,
    val exercise: Exercise,
    val weightKg: Double?,
    val reps: Int?,
    val setType: String = "working",
) {
    val isWorking: Boolean get() = setType == "working" && (reps ?: 0) > 0
}

/** Mejor marca de un ejercicio en un entreno (un punto de la gráfica). */
data class ExercisePoint(
    val workoutId: String,
    val date: Long,
    val bestE1rmKg: Double?,
    val topWeightKg: Double?,
    val bestReps: Int,
    val volumeKg: Double,
    val sets: Int,
)

enum class RecordKind { E1RM, WEIGHT, REPS }

data class PersonalRecord(
    val exercise: Exercise,
    val kind: RecordKind,
    /** kg para E1RM y WEIGHT; repeticiones (o segundos) para REPS. */
    val value: Double,
    val weightKg: Double?,
    val reps: Int,
    val date: Long,
    val workoutId: String,
)

data class Consistency(
    val sessionsThisWeek: Int,
    /** Semanas seguidas con al menos [TrainingStats.WHO_MIN_SESSIONS] sesiones (la actual cuenta si ya lo cumple). */
    val weekStreak: Int,
)

/**
 * Estadísticas del historial (PLAN.md Fase 1): 1RM estimado, récords, volumen semanal por músculo
 * (series efectivas con el mismo recuento fraccional que el generador, VOL_FRACTIONAL) y constancia
 * frente al mínimo de 2 días de fuerza por semana de la OMS (HEALTH_MIN_2D).
 */
object TrainingStats {

    /** Por encima, las fórmulas de 1RM pierden precisión (LeSuer et al. 1997). */
    const val MAX_REPS_FOR_E1RM = 10
    const val WHO_MIN_SESSIONS = 2

    /** Fórmula de Epley: peso × (1 + reps / 30). Con 1 repetición, el propio peso. */
    fun estimatedOneRm(weightKg: Double?, reps: Int?): Double? {
        if (weightKg == null || weightKg <= 0.0 || reps == null || reps < 1 || reps > MAX_REPS_FOR_E1RM) return null
        return if (reps == 1) weightKg else weightKg * (1 + reps / 30.0)
    }

    private fun isBodyweight(e: Exercise) = e.equipment == setOf(Equipment.BODYWEIGHT)

    fun exerciseHistory(sets: List<LoggedSet>, exerciseId: String): List<ExercisePoint> =
        sets.filter { it.exercise.id == exerciseId && it.isWorking }
            .groupBy { it.workoutId }
            .map { (id, s) ->
                ExercisePoint(
                    workoutId = id,
                    date = s.first().workoutStartedAt,
                    bestE1rmKg = s.mapNotNull { estimatedOneRm(it.weightKg, it.reps) }.maxOrNull(),
                    topWeightKg = s.mapNotNull { it.weightKg }.filter { it > 0 }.maxOrNull(),
                    bestReps = s.maxOf { it.reps ?: 0 },
                    volumeKg = s.sumOf { (it.weightKg ?: 0.0) * (it.reps ?: 0) },
                    sets = s.size,
                )
            }
            .sortedBy { it.date }

    /** Récord vigente de cada ejercicio: 1RM estimado si hay carga; si no, máximo de repeticiones. */
    fun records(sets: List<LoggedSet>): List<PersonalRecord> =
        sets.filter { it.isWorking }
            .groupBy { it.exercise.id }
            .mapNotNull { (_, s) -> bestOf(s) }
            .sortedBy { it.exercise.nameEs }

    /** Récords batidos en [workoutId] respecto a todo lo anterior (para el resumen del entreno). */
    fun newRecords(sets: List<LoggedSet>, workoutId: String): List<PersonalRecord> {
        val current = sets.filter { it.workoutId == workoutId && it.isWorking }
        val startedAt = current.firstOrNull()?.workoutStartedAt ?: return emptyList()
        val before = sets.filter { it.isWorking && it.workoutId != workoutId && it.workoutStartedAt < startedAt }
        return current.groupBy { it.exercise.id }.mapNotNull { (id, s) ->
            val now = bestOf(s) ?: return@mapNotNull null
            val previous = before.filter { it.exercise.id == id }
            if (previous.isEmpty()) return@mapNotNull null // la primera vez no es un récord
            val old = bestOf(previous, now.kind)
            if (old == null || now.value > old.value + 1e-9) now else null
        }
    }

    private fun bestOf(s: List<LoggedSet>, kind: RecordKind? = null): PersonalRecord? {
        val exercise = s.first().exercise
        val k = kind ?: when {
            isBodyweight(exercise) || exercise.timed -> RecordKind.REPS
            s.any { estimatedOneRm(it.weightKg, it.reps) != null } -> RecordKind.E1RM
            s.any { (it.weightKg ?: 0.0) > 0 } -> RecordKind.WEIGHT
            else -> RecordKind.REPS
        }
        val best = when (k) {
            RecordKind.E1RM -> s.filter { estimatedOneRm(it.weightKg, it.reps) != null }
                .maxWithOrNull(compareBy({ estimatedOneRm(it.weightKg, it.reps)!! }, { -it.workoutStartedAt }))
                ?.let { it to estimatedOneRm(it.weightKg, it.reps)!! }
            RecordKind.WEIGHT -> s.filter { (it.weightKg ?: 0.0) > 0 }
                .maxWithOrNull(compareBy({ it.weightKg!! }, { it.reps ?: 0 }, { -it.workoutStartedAt }))
                ?.let { it to it.weightKg!! }
            RecordKind.REPS -> s.maxWithOrNull(compareBy({ it.reps ?: 0 }, { -it.workoutStartedAt }))
                ?.let { it to (it.reps ?: 0).toDouble() }
        } ?: return null
        val (set, value) = best
        return PersonalRecord(exercise, k, value, set.weightKg, set.reps ?: 0, set.workoutStartedAt, set.workoutId)
    }

    /** Lunes 00:00 (hora local) de la semana que contiene [millis]. */
    fun weekStart(millis: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .atStartOfDay(zone).toInstant().toEpochMilli()

    private fun weekOf(millis: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Series efectivas por músculo en la semana que empieza en [weekStartMillis]. */
    fun weeklySetsByMuscle(sets: List<LoggedSet>, weekStartMillis: Long, zone: ZoneId): Map<MuscleGroup, Double> {
        val week = weekOf(weekStartMillis, zone)
        val inWeek = sets.filter { it.isWorking && weekOf(it.workoutStartedAt, zone) == week }
        return FractionalVolume.weeklySetsByMuscle(
            inWeek.groupBy { it.exercise.id }.map { (_, s) -> PlannedExercise(s.first().exercise, s.size) },
        )
    }

    /** [workoutStarts]: inicio de cada entreno terminado. */
    fun consistency(workoutStarts: List<Long>, now: Long, zone: ZoneId): Consistency {
        val perWeek = workoutStarts.groupingBy { weekOf(it, zone) }.eachCount()
        val thisWeek = weekOf(now, zone)
        val current = perWeek[thisWeek] ?: 0
        // La semana en curso aún puede completarse: si no llega al mínimo, la racha se cuenta desde la anterior
        var week = if (current >= WHO_MIN_SESSIONS) thisWeek else thisWeek.minusWeeks(1)
        var streak = 0
        while ((perWeek[week] ?: 0) >= WHO_MIN_SESSIONS) {
            streak++
            week = week.minusWeeks(1)
        }
        return Consistency(current, streak)
    }
}
