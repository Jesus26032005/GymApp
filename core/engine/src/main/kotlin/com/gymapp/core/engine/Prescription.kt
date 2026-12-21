package com.gymapp.core.engine

import com.gymapp.core.evidence.EvidenceCatalog
import com.gymapp.core.model.Experience
import com.gymapp.core.model.Goal
import com.gymapp.core.model.Mechanic

/**
 * Repeticiones, proximidad al fallo y descanso de un ejercicio (PLAN.md §2.2 y §3.2 paso 4).
 * [rir] = repeticiones en reserva; [workSeconds] se usa para estimar la duración de la sesión.
 */
data class Prescription(
    val reps: IntRange,
    val rir: IntRange,
    val restSeconds: Int,
    val workSeconds: Int,
    val loadNoteEs: String,
    val ruleCodes: List<String>,
)

object Prescriptions {

    /** Descanso mínimo: por debajo de 60 s se pierde algo de hipertrofia (REST_60_90). */
    const val MIN_REST_SECONDS = 60

    /**
     * @param lowIntensity PAR-Q+ con alguna respuesta positiva: intensidad baja hasta tener el visto bueno médico.
     */
    fun forExercise(goal: Goal, mechanic: Mechanic, experience: Experience, lowIntensity: Boolean): Prescription {
        val compound = mechanic == Mechanic.COMPOUND
        val novice = experience == Experience.NONE || experience == Experience.BEGINNER

        if (lowIntensity) {
            return Prescription(
                reps = 10..15, rir = 3..4, restSeconds = 90, workSeconds = 45,
                loadNoteEs = "Carga ligera: deberías poder hacer 3–4 repeticiones más al terminar cada serie.",
                ruleCodes = listOf(EvidenceCatalog.HEALTH_MIN_2D, EvidenceCatalog.RIR_NOT_FAILURE),
            )
        }

        val base = when (goal) {
            Goal.STRENGTH -> if (compound) {
                Prescription(3..6, 2..3, 180, 25, "Carga alta (~80 % 1RM o más).", listOf(EvidenceCatalog.LOAD_STRENGTH))
            } else {
                Prescription(8..12, 1..2, 75, 40, "Accesorio: carga moderada.", listOf(EvidenceCatalog.LOAD_HYPERTROPHY))
            }
            Goal.POWER -> if (compound) {
                Prescription(3..5, 3..4, 180, 20, "30–70 % 1RM, cada repetición a máxima velocidad.", listOf(EvidenceCatalog.POWER_VELOCITY))
            } else {
                Prescription(8..12, 2..3, 75, 40, "Accesorio: carga moderada.", listOf(EvidenceCatalog.LOAD_HYPERTROPHY))
            }
            Goal.HYPERTROPHY -> if (compound) {
                Prescription(6..10, 1..3, 120, 40, "Carga que te deje cerca del fallo dentro del rango.", listOf(EvidenceCatalog.LOAD_HYPERTROPHY))
            } else {
                Prescription(10..15, 0..2, 75, 40, "Carga que te deje cerca del fallo dentro del rango.", listOf(EvidenceCatalog.LOAD_HYPERTROPHY))
            }
            Goal.HEALTH, Goal.FAT_LOSS -> if (compound) {
                Prescription(8..12, 2..3, 90, 40, "Carga moderada.", listOf(EvidenceCatalog.LOAD_HYPERTROPHY, EvidenceCatalog.HEALTH_MIN_2D))
            } else {
                Prescription(10..15, 1..2, 60, 40, "Carga moderada.", listOf(EvidenceCatalog.LOAD_HYPERTROPHY))
            }
        }

        // Principiantes: lejos del fallo mientras aprenden la técnica (ACSM 2026: el fallo no es necesario).
        val rir = if (novice) maxOf(base.rir.first, 2)..maxOf(base.rir.last, 3) else base.rir
        return base.copy(
            rir = rir,
            restSeconds = maxOf(base.restSeconds, MIN_REST_SECONDS),
            ruleCodes = base.ruleCodes + EvidenceCatalog.RIR_NOT_FAILURE + EvidenceCatalog.REST_60_90,
        )
    }
}
