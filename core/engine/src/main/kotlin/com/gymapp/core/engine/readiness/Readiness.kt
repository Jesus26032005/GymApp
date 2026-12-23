package com.gymapp.core.engine.readiness

import com.gymapp.core.evidence.EvidenceCatalog
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Datos de recuperación de una noche, ya resumidos (los valores crudos de Health Connect no se guardan).
 * [hrvHistoryMs] y [restingHrHistory]: un valor por día de las últimas semanas, sin incluir hoy.
 */
data class RecoveryInput(
    val sleepMinutes: Int?,
    val hrvMs: Double?,
    val hrvHistoryMs: List<Double> = emptyList(),
    val restingHr: Double?,
    val restingHrHistory: List<Double> = emptyList(),
)

data class ReadinessPart(val nameEs: String, val score: Int, val detailEs: String, val ruleCode: String, val weight: Double)

data class ReadinessResult(
    /** 0–100. */
    val score: Int,
    val parts: List<ReadinessPart>,
    /** Fracción de series que se quita hoy (0, 0,2 o 0,3). */
    val volumeReduction: Double,
    val adviceEs: String,
) {
    val ruleCodes: List<String> get() = parts.map { it.ruleCode }.distinct()
}

/**
 * Readiness Score (PLAN.md §3.3): sueño de anoche, variabilidad de la frecuencia cardiaca (VFC, RMSSD)
 * y pulso en reposo frente a tu propia línea base. Con poca recuperación se quitan series (no carga):
 * un 20 % por debajo de 60 puntos y un 30 % por debajo de 40. Es una sugerencia: siempre se puede
 * entrenar normal.
 *
 * Pesos: sueño 50, VFC 30, pulso 20; si falta alguno, se reparte entre los que hay. La evidencia es
 * moderada para el sueño (Craven et al. 2022: una mala noche quita ~3 % de fuerza) y baja para VFC y pulso.
 */
object Readiness {

    const val SLEEP_WEIGHT = 0.5
    const val HRV_WEIGHT = 0.3
    const val RHR_WEIGHT = 0.2
    /** Días de historial necesarios para comparar con la línea base. */
    const val MIN_BASELINE_DAYS = 7
    const val MILD_BELOW = 60
    const val LOW_BELOW = 40
    const val MILD_REDUCTION = 0.2
    const val LOW_REDUCTION = 0.3

    fun compute(input: RecoveryInput): ReadinessResult? {
        val parts = listOfNotNull(sleepPart(input.sleepMinutes), hrvPart(input), restingPart(input))
        if (parts.isEmpty()) return null
        val score = (parts.sumOf { it.score * it.weight } / parts.sumOf { it.weight }).roundToInt().coerceIn(0, 100)
        val reduction = reductionFor(score)
        val advice = when (reduction) {
            LOW_REDUCTION -> "Recuperación baja: hoy un 30\u00a0% menos de series, con la misma carga. Si te encuentras bien, puedes entrenar normal."
            MILD_REDUCTION -> "Recuperación algo baja: hoy un 20\u00a0% menos de series, con la misma carga."
            else -> "Buena recuperación: entreno normal."
        }
        return ReadinessResult(score, parts, reduction, advice)
    }

    /** Fracción de series que se quita con esta puntuación (la que se guarda en el entreno). */
    fun reductionFor(score: Int): Double = when {
        score < LOW_BELOW -> LOW_REDUCTION
        score < MILD_BELOW -> MILD_REDUCTION
        else -> 0.0
    }

    /** Series que tocan hoy con la reducción aplicada, redondeando (al menos 1): 4 → 3, 3 → 2. */
    fun sets(planned: Int, reduction: Double): Int =
        if (reduction <= 0.0) planned else (planned * (1 - reduction)).roundToInt().coerceIn(1, planned)

    /** ≥ 7 h = 100 (recomendación para adultos); 4 h o menos = 10; lineal entre medias. */
    internal fun sleepPart(minutes: Int?): ReadinessPart? {
        if (minutes == null || minutes <= 0) return null
        val hours = minutes / 60.0
        val score = when {
            hours >= 7 -> 100.0
            hours <= 4 -> 10.0
            else -> 10 + (hours - 4) / 3 * 90
        }.roundToInt()
        return ReadinessPart("Sueño", score, "${minutes / 60} h ${minutes % 60} min", EvidenceCatalog.READINESS_SLEEP, SLEEP_WEIGHT)
    }

    /** VFC de hoy frente a tu media (en logaritmo, como es habitual con RMSSD): ≥ −0,5 DE = 100; −2 DE = 20. */
    internal fun hrvPart(input: RecoveryInput): ReadinessPart? {
        val today = input.hrvMs?.takeIf { it > 0 } ?: return null
        val history = input.hrvHistoryMs.filter { it > 0 }
        if (history.size < MIN_BASELINE_DAYS) return null
        val logs = history.map { ln(it) }
        val mean = logs.average()
        val sd = sqrt(logs.sumOf { (it - mean) * (it - mean) } / (logs.size - 1)).coerceAtLeast(0.05)
        val z = (ln(today) - mean) / sd
        val score = when {
            z >= -0.5 -> 100.0
            z <= -2.0 -> 20.0
            else -> 100 - (-0.5 - z) / 1.5 * 80
        }.roundToInt()
        val pct = ((today / kotlin.math.exp(mean) - 1) * 100).roundToInt()
        return ReadinessPart("VFC", score, "${today.roundToInt()} ms (${versusMean(pct, "\u00a0%")})", EvidenceCatalog.READINESS_HRV, HRV_WEIGHT)
    }

    /** Pulso en reposo frente a tu media: igual o menos = 100; +10 lpm = 20. */
    internal fun restingPart(input: RecoveryInput): ReadinessPart? {
        val today = input.restingHr?.takeIf { it > 0 } ?: return null
        val history = input.restingHrHistory.filter { it > 0 }
        if (history.size < MIN_BASELINE_DAYS) return null
        val diff = today - history.average()
        val score = when {
            diff <= 0 -> 100.0
            diff >= 10 -> 20.0
            else -> 100 - diff * 8
        }.roundToInt()
        return ReadinessPart("Pulso en reposo", score, "${today.roundToInt()} lpm (${versusMean(diff.roundToInt(), " lpm")})", EvidenceCatalog.READINESS_HRV, RHR_WEIGHT)
    }

    private fun versusMean(v: Int, unit: String) = when {
        v > 0 -> "$v$unit por encima de tu media"
        v < 0 -> "${-v}$unit por debajo de tu media"
        else -> "igual que tu media"
    }
}
