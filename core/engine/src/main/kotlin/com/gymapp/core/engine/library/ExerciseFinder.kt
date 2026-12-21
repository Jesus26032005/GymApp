package com.gymapp.core.engine.library

import com.gymapp.core.model.BodyArea
import com.gymapp.core.model.Equipment
import com.gymapp.core.model.Exercise
import com.gymapp.core.model.MovementPattern
import com.gymapp.core.model.MuscleGroup
import java.text.Normalizer
import kotlin.math.abs

/**
 * Filtros de la biblioteca de ejercicios.
 * @param equipment equipo disponible (null = cualquiera); el peso corporal siempre está disponible.
 * @param injuries zonas con lesión o molestia: sus ejercicios contraindicados se ocultan salvo [showContraindicated].
 */
data class ExerciseQuery(
    val text: String = "",
    val muscle: MuscleGroup? = null,
    val pattern: MovementPattern? = null,
    val equipment: Set<Equipment>? = null,
    val injuries: Set<BodyArea> = emptySet(),
    val showContraindicated: Boolean = false,
)

/** Búsqueda y sustitución de ejercicios del catálogo base (y, más adelante, del importado de wger). */
object ExerciseFinder {

    val catalog: List<Exercise> get() = BaseExerciseLibrary.all + BaseExerciseLibrary.balance

    /** Minúsculas y sin tildes: "biceps" encuentra "Bíceps". */
    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase().trim()

    fun fits(exercise: Exercise, equipment: Set<Equipment>?, injuries: Set<BodyArea>): Boolean =
        (equipment == null || exercise.equipment.all { it in equipment + Equipment.BODYWEIGHT }) &&
            exercise.contraindications.none { it in injuries }

    fun isContraindicated(exercise: Exercise, injuries: Set<BodyArea>): Boolean = exercise.contraindications.any { it in injuries }

    fun search(query: ExerciseQuery, library: List<Exercise> = catalog): List<Exercise> {
        val words = normalize(query.text).split(Regex("\\s+")).filter { it.isNotEmpty() }
        return library
            .asSequence()
            .filter { ex -> query.equipment == null || ex.equipment.all { it in query.equipment + Equipment.BODYWEIGHT } }
            .filter { ex -> query.showContraindicated || !isContraindicated(ex, query.injuries) }
            .filter { ex -> query.muscle == null || query.muscle in ex.primaryMuscles || query.muscle in ex.secondaryMuscles }
            .filter { ex -> query.pattern == null || ex.pattern == query.pattern }
            .filter { ex ->
                if (words.isEmpty()) return@filter true
                val haystack = normalize(
                    ex.nameEs + " " + (ex.primaryMuscles + ex.secondaryMuscles).joinToString(" ") { it.nameEs } +
                        " " + ex.equipment.joinToString(" ") { it.nameEs },
                )
                words.all { it in haystack }
            }
            .sortedWith(
                compareBy<Exercise>(
                    { if (query.muscle != null && query.muscle !in it.primaryMuscles) 1 else 0 }, // primero los que lo trabajan como principal
                    { if (words.isNotEmpty() && !normalize(it.nameEs).startsWith(words.first())) 1 else 0 },
                    { it.skill },
                    { normalize(it.nameEs) },
                ),
            )
            .toList()
    }

    /**
     * Sustitutos para "máquina ocupada", falta de equipo o molestias: mismo patrón de movimiento
     * (o, en aislamiento y core, mismo músculo principal), compatibles con el equipo y las lesiones.
     */
    fun alternatives(
        exercise: Exercise,
        equipment: Set<Equipment>?,
        injuries: Set<BodyArea>,
        limit: Int = 8,
        library: List<Exercise> = BaseExerciseLibrary.all,
    ): List<Exercise> {
        val byMuscle = exercise.pattern == MovementPattern.ISOLATION || exercise.pattern == MovementPattern.CORE
        return library
            .filter { it.id != exercise.id && fits(it, equipment, injuries) }
            .filter { if (byMuscle) it.primaryMuscles.any { m -> m in exercise.primaryMuscles } else it.pattern == exercise.pattern }
            .sortedWith(
                compareBy<Exercise>(
                    { -(it.primaryMuscles intersect exercise.primaryMuscles).size },
                    { if (it.mechanic == exercise.mechanic) 0 else 1 },
                    { abs(loadClass(it) - loadClass(exercise)) }, // una barra se cambia antes por mancuernas que por flexiones
                    { abs(it.skill - exercise.skill) },
                    { normalize(it.nameEs) },
                ),
            )
            .take(limit)
    }

    /** 0 carga externa graduable, 1 bandas, 2 solo peso corporal. */
    private fun loadClass(e: Exercise): Int = when {
        e.equipment.any { it in LOADABLE } -> 0
        Equipment.BANDS in e.equipment -> 1
        else -> 2
    }

    private val LOADABLE = setOf(Equipment.BARBELL, Equipment.DUMBBELL, Equipment.KETTLEBELL, Equipment.MACHINE, Equipment.CABLE)
}
