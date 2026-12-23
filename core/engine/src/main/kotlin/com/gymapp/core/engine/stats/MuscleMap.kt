package com.gymapp.core.engine.stats

import com.gymapp.core.engine.FractionalVolume
import com.gymapp.core.evidence.EvidenceCatalog
import com.gymapp.core.model.MuscleGroup
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Color del músculo en el mapa: series de la semana frente al objetivo de tu rutina. */
enum class MuscleLevel { NONE, BELOW_MINIMUM, ON_TRACK, TARGET_MET }

data class MuscleWeek(
    val muscle: MuscleGroup,
    /** Series efectivas de la semana (las indirectas cuentan 0,5). */
    val sets: Double,
    /** Entrenos de la semana con al menos 1 serie efectiva para este músculo. */
    val sessions: Int,
    /** Días desde la última serie que le llegó (directa o indirecta); null si nunca. */
    val daysSinceLast: Int?,
    val level: MuscleLevel,
) {
    /** Grupo grande entrenado esta semana, pero menos de 2 veces (FREQ_2X). Sin entrenar no cuenta: ya se ve. */
    val belowFrequency: Boolean get() = muscle.major && sessions in 1 until MuscleMap.MIN_SESSIONS
}

/**
 * Datos del mapa de calor muscular (PLAN.md Fase 2): para cada músculo, series de la semana con el
 * recuento fraccional (VOL_FRACTIONAL) frente al objetivo de la rutina (VOL_START_10), sesiones de la
 * semana frente al mínimo de 2 (FREQ_2X) y días desde la última vez. No se estima un «% de recuperación»:
 * no hay evidencia sólida para ponerle un número.
 */
object MuscleMap {

    const val MIN_SESSIONS = 2
    /** Sin rutina generada: ~10 series semanales por músculo (VOL_START_10). */
    const val DEFAULT_TARGET = 10.0

    val ruleCodes = listOf(EvidenceCatalog.VOL_START_10, EvidenceCatalog.VOL_FRACTIONAL, EvidenceCatalog.FREQ_2X)

    fun week(
        sets: List<LoggedSet>,
        weekStartMillis: Long,
        now: Long,
        zone: ZoneId,
        target: Double?,
        minimum: Double?,
    ): List<MuscleWeek> {
        val goal = target ?: DEFAULT_TARGET
        val floor = minimum ?: goal
        val inWeek = sets.filter { it.isWorking && it.workoutStartedAt >= weekStartMillis && it.workoutStartedAt <= now }
        val weekly = TrainingStats.weeklySetsByMuscle(sets, weekStartMillis + HALF_WEEK, zone)
        val perWorkout = inWeek.groupBy { it.workoutId }.mapValues { (_, s) ->
            FractionalVolume.weeklySetsByMuscle(s.groupBy { it.exercise.id }.map { (_, e) -> com.gymapp.core.engine.PlannedExercise(e.first().exercise, e.size) })
        }
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return MuscleGroup.entries.map { m ->
            val total = weekly.getValue(m)
            val sessions = perWorkout.values.count { it.getValue(m) >= 1.0 }
            val last = sets.filter { it.isWorking && it.workoutStartedAt <= now && (m in it.exercise.primaryMuscles || m in it.exercise.secondaryMuscles) }
                .maxOfOrNull { it.workoutStartedAt }
            val days = last?.let { ChronoUnit.DAYS.between(Instant.ofEpochMilli(it).atZone(zone).toLocalDate(), today).toInt() }
            val level = when {
                total <= 0.0 -> MuscleLevel.NONE
                total >= goal -> MuscleLevel.TARGET_MET
                total >= floor -> MuscleLevel.ON_TRACK
                else -> MuscleLevel.BELOW_MINIMUM
            }
            MuscleWeek(m, total, sessions, days, level)
        }
    }

    fun describe(w: MuscleWeek): String {
        val sets = if (w.sets % 1.0 == 0.0) w.sets.toInt().toString() else w.sets.toString().replace('.', ',')
        val last = when (w.daysSinceLast) {
            null -> "sin entrenar todavía"
            0 -> "entrenado hoy"
            1 -> "hace 1 día"
            else -> "hace ${w.daysSinceLast} días"
        }
        val freq = if (w.belowFrequency) " · ${w.sessions} de $MIN_SESSIONS sesiones" else ""
        return "$sets series esta semana$freq · $last"
    }

    private const val HALF_WEEK = 3L * 24 * 60 * 60 * 1000 + 12L * 60 * 60 * 1000
}
