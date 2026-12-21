package com.gymapp.core.engine.screening

import com.gymapp.core.evidence.EvidenceCatalog
import java.time.Duration
import java.time.Instant

/**
 * Cribado previo al ejercicio basado en las preguntas generales del PAR-Q+ (regla SCREENING_PARQ).
 *
 * Los textos son una redacción propia en español de los siete temas del PAR-Q+, no el formulario
 * oficial. Antes de publicar conviene sustituirlos por la versión oficial en español y pedir permiso
 * a la PAR-Q+ Collaboration (eparmedx.com). Las respuestas no se guardan ni se sincronizan:
 * solo el resultado (parq_flagged) y la fecha.
 */
object HealthScreening {

    data class Question(val id: String, val textEs: String)

    val questions: List<Question> = listOf(
        Question("heart", "¿Algún médico te ha dicho que tienes una enfermedad del corazón o la tensión arterial alta?"),
        Question("chest_pain", "¿Sientes dolor en el pecho en reposo, en tu día a día o al hacer actividad física?"),
        Question("dizziness", "¿Has perdido el equilibrio por mareo o has perdido el conocimiento en los últimos 12 meses? (Responde «no» si el mareo fue por respirar muy rápido durante un esfuerzo intenso.)"),
        Question("chronic", "¿Te han diagnosticado alguna otra enfermedad crónica, aparte del corazón o la tensión alta?"),
        Question("medication", "¿Tomas actualmente medicación recetada para una enfermedad crónica?"),
        Question("musculoskeletal", "¿Tienes ahora (o has tenido en los últimos 12 meses) algún problema de huesos, articulaciones o músculos que pueda empeorar al hacer más actividad física?"),
        Question("supervision", "¿Algún médico te ha dicho que solo debes hacer actividad física con supervisión médica?"),
    )

    const val MIN_AGE = 16
    const val ADULT_AGE = 18
    const val OLDER_AGE = 65

    /** Pasado este tiempo, o si cambia tu salud, se pide repetir el cuestionario (indicación del propio PAR-Q+). */
    val VALIDITY: Duration = Duration.ofDays(365)

    sealed interface Result {
        val ruleCode: String get() = EvidenceCatalog.SCREENING_PARQ

        /** Ninguna respuesta positiva: puede empezar, de forma progresiva. */
        data object Clear : Result

        /** Alguna respuesta positiva: aviso médico y rutina de intensidad baja. */
        data class SeeProfessional(val positiveIds: List<String>) : Result

        /** Por debajo de la edad mínima de la app. */
        data object TooYoung : Result
    }

    fun evaluate(answers: Map<String, Boolean>, age: Int): Result {
        require(questions.all { it.id in answers }) { "Faltan respuestas del cuestionario" }
        if (age < MIN_AGE) return Result.TooYoung
        val positive = questions.filter { answers[it.id] == true }.map { it.id }
        return if (positive.isEmpty()) Result.Clear else Result.SeeProfessional(positive)
    }

    fun isExpired(completedAt: Instant?, now: Instant): Boolean =
        completedAt == null || Duration.between(completedAt, now) > VALIDITY

    fun ageIn(year: Int, birthYear: Int): Int = year - birthYear
}
