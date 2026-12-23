package com.gymapp.core.engine.session

import com.gymapp.core.engine.stats.LoggedSet
import com.gymapp.core.evidence.EvidenceCatalog
import com.gymapp.core.model.Equipment
import com.gymapp.core.model.Exercise
import kotlin.math.ceil
import kotlin.math.roundToInt

enum class TrendStatus { PROGRESSING, STALLED, REGRESSING, NOT_ENOUGH_DATA }

data class ExerciseTrend(
    val exercise: Exercise,
    val status: TrendStatus,
    /** Sesiones seguidas desde la última mejora. */
    val sessionsWithoutProgress: Int,
    /** Sesiones recientes analizadas. */
    val sessions: Int,
)

/** Recomendación de una semana de descarga (DELOAD_4_8). */
data class DeloadAdvice(val stalled: List<Exercise>, val textEs: String, val ruleCode: String = EvidenceCatalog.DELOAD_4_8)

/**
 * Detección de estancamiento (PLAN.md §3.3): 3 sesiones seguidas sin mejorar el rendimiento de un
 * ejercicio → sugerir otra variante o bajar la carga. Si se estancan varios a la vez, lo más probable
 * es la fatiga acumulada → sugerir una semana de descarga.
 *
 * Rendimiento de una sesión = mejor serie según Epley (peso × (1 + reps/30)), sin el tope de 10 reps:
 * aquí no se estima un 1RM, solo se compara una sesión con otra del mismo ejercicio. Sin carga
 * (peso corporal o por tiempo), las repeticiones o segundos de la mejor serie.
 */
object PlateauDetector {

    const val STALL_SESSIONS = 3
    /** Mejoras menores (redondeos, 0,5 kg en 100) no cuentan como progreso. */
    const val MIN_IMPROVEMENT = 0.01
    /** Dos sesiones seguidas un 5 % por debajo del mejor valor: retroceso. */
    const val REGRESSION = 0.05
    /** Solo se mira lo reciente: tras un parón largo, lo esperable es recuperar, no estancarse. */
    const val WINDOW_MS = 8L * 7 * 24 * 60 * 60 * 1000
    /** Ejercicios estancados a la vez para proponer una descarga. */
    const val DELOAD_MIN_STALLED = 2
    const val DELOAD_MIN_SHARE = 1.0 / 3

    fun sessionScore(sets: List<LoggedSet>): Double? {
        val working = sets.filter { it.isWorking }
        if (working.isEmpty()) return null
        val exercise = working.first().exercise
        val unloaded = exercise.timed || exercise.equipment == setOf(Equipment.BODYWEIGHT) || working.none { (it.weightKg ?: 0.0) > 0 }
        return if (unloaded) {
            working.maxOf { it.reps ?: 0 }.toDouble()
        } else {
            working.filter { (it.weightKg ?: 0.0) > 0 }.maxOf { it.weightKg!! * (1 + (it.reps ?: 0) / 30.0) }
        }
    }

    /** [sets]: series de un mismo ejercicio en entrenos terminados. */
    fun trend(exercise: Exercise, sets: List<LoggedSet>, now: Long): ExerciseTrend {
        val scores = sets.filter { it.exercise.id == exercise.id && it.workoutStartedAt >= now - WINDOW_MS }
            .groupBy { it.workoutId }
            .mapNotNull { (_, s) -> sessionScore(s)?.let { s.first().workoutStartedAt to it } }
            .sortedBy { it.first }
            .map { it.second }
        if (scores.size < STALL_SESSIONS + 1) return ExerciseTrend(exercise, TrendStatus.NOT_ENOUGH_DATA, 0, scores.size)

        var best = scores.first()
        var lastImprovement = 0
        scores.forEachIndexed { i, s ->
            if (i > 0 && s > best * (1 + MIN_IMPROVEMENT)) lastImprovement = i
            best = maxOf(best, s)
        }
        val since = scores.lastIndex - lastImprovement
        val regressing = since >= 2 && scores.takeLast(2).all { it < best * (1 - REGRESSION) }
        val status = when {
            regressing -> TrendStatus.REGRESSING
            since >= STALL_SESSIONS -> TrendStatus.STALLED
            else -> TrendStatus.PROGRESSING
        }
        return ExerciseTrend(exercise, status, since, scores.size)
    }

    fun trends(sets: List<LoggedSet>, now: Long): List<ExerciseTrend> =
        sets.groupBy { it.exercise.id }.map { (_, s) -> trend(s.first().exercise, s, now) }

    /** Varios ejercicios estancados o en retroceso a la vez → descarga. Si no, null. */
    fun deloadAdvice(trends: List<ExerciseTrend>): DeloadAdvice? {
        val tracked = trends.filter { it.status != TrendStatus.NOT_ENOUGH_DATA }
        val stuck = tracked.filter { it.status == TrendStatus.STALLED || it.status == TrendStatus.REGRESSING }
        if (stuck.size < DELOAD_MIN_STALLED || stuck.size < tracked.size * DELOAD_MIN_SHARE) return null
        return DeloadAdvice(
            stuck.map { it.exercise },
            "${stuck.size} ejercicios llevan $STALL_SESSIONS sesiones o más sin mejorar. Suele ser fatiga acumulada: " +
                "una semana de descarga (la mitad de series y un 10 % menos de carga) ayuda a recuperarte.",
        )
    }

    /** Pista para un ejercicio estancado (cuando no toca descarga general). */
    fun hint(trend: ExerciseTrend): ProgressionHint? = when (trend.status) {
        TrendStatus.STALLED -> ProgressionHint(
            "Llevas ${trend.sessionsWithoutProgress} sesiones sin mejorar aquí. Prueba a bajar la carga un 10 % y volver a subir, " +
                "o cámbialo por una variante desde el editor de la rutina.",
            EvidenceCatalog.DELOAD_4_8,
        )
        TrendStatus.REGRESSING -> ProgressionHint(
            "Rindes menos que hace unas sesiones. Revisa sueño y descanso; si sigue, haz una semana de descarga.",
            EvidenceCatalog.DELOAD_4_8,
        )
        else -> null
    }
}

/** Semana de descarga: mitad de series (al menos 1), −10 % de carga y 2 repeticiones más en reserva. */
object Deload {
    const val LOAD_FACTOR = 0.9
    const val SET_FACTOR = 0.5
    const val EXTRA_RIR = 2
    const val DAYS = 7
    const val MAX_RIR = 4

    fun plan(plan: PlannedSets): PlannedSets = plan.copy(
        sets = ceil(plan.sets * SET_FACTOR).toInt().coerceAtLeast(1),
        // La sesión en vivo ofrece RIR 0–4
        targetRir = ((plan.targetRir ?: 1) + EXTRA_RIR).coerceAtMost(MAX_RIR),
    )

    fun suggestion(exercise: Exercise, plan: PlannedSets, previous: List<PreviousSet>): ExerciseSuggestion {
        val reduced = plan(plan)
        val lastWeight = previous.mapNotNull { it.weightKg }.filter { it > 0 }.maxOrNull()
        val weight = lastWeight?.let { lighter(it, exercise) }
        return ExerciseSuggestion(
            List(reduced.sets) { SuggestedSet(weight, reduced.repMin) },
            ProgressionHint(
                "Semana de descarga: ${reduced.sets} ${if (reduced.sets == 1) "serie" else "series"}" +
                    (weight?.let { " con ${SessionCoach.formatKg(it)} kg" } ?: "") + ", lejos del fallo.",
                EvidenceCatalog.DELOAD_4_8,
            ),
        )
    }

    private fun lighter(weightKg: Double, exercise: Exercise): Double {
        val step = SessionCoach.step(exercise)
        return (((weightKg * LOAD_FACTOR) / step).roundToInt() * step).coerceAtLeast(0.0)
    }
}
