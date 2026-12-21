package com.gymapp.core.data.transfer

import com.gymapp.core.data.db.WorkoutEntity
import com.gymapp.core.data.db.WorkoutSetEntity
import com.gymapp.core.engine.library.BaseExerciseLibrary
import com.gymapp.core.engine.library.ExerciseAliases
import com.gymapp.core.model.Exercise
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

enum class CsvFormat(val labelEs: String) { GYMAPP("GymApp"), STRONG("Strong"), HEVY("Hevy") }

data class ImportedSet(
    val exercise: Exercise,
    val setType: String,
    val weightKg: Double?,
    val reps: Int?,
    val rir: Int?,
    val rpe: Double?,
)

data class ImportedWorkout(val id: String, val title: String, val startedAt: Long, val endedAt: Long?, val sets: List<ImportedSet>) {
    /** Id estable por serie: reimportar el mismo archivo no duplica nada. */
    fun setId(index: Int): String = UUID.nameUUIDFromBytes("import:$id:$index".toByteArray()).toString()
}

/** Resultado de leer un CSV, para enseñarlo antes de guardar. */
data class WorkoutImport(
    val format: CsvFormat,
    val workouts: List<ImportedWorkout>,
    /** Ejercicios sin equivalencia en el catálogo → número de series que se omiten. */
    val unmatched: Map<String, Int>,
    /** Filas sin repeticiones ni tiempo (cardio por distancia, notas…). */
    val skippedRows: Int,
) {
    val setCount: Int get() = workouts.sumOf { it.sets.size }
}

/**
 * Historial de entrenos en CSV.
 * - Exporta en el formato propio (una fila por serie, peso en kg, fechas en hora local).
 * - Importa ese formato y los de Strong y Hevy, detectándolos por la cabecera.
 */
object WorkoutCsv {

    val HEADER = listOf("date", "workout", "duration_min", "exercise", "exercise_id", "set_order", "set_type", "weight_kg", "reps", "rir", "rpe")
    private val LOCAL = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    fun export(workouts: List<WorkoutEntity>, sets: List<WorkoutSetEntity>, dayNames: Map<String, String>, zone: ZoneId): String {
        val byWorkout = sets.filter { it.deletedAt == null }.groupBy { it.workoutId }
        val rows = mutableListOf<List<Any?>>(HEADER)
        workouts.filter { it.deletedAt == null && it.endedAt != null }.sortedBy { it.startedAt }.forEach { w ->
            val date = LOCAL.format(Instant.ofEpochMilli(w.startedAt).atZone(zone))
            val title = w.routineDayId?.let { dayNames[it] } ?: "Entreno"
            val minutes = ((w.endedAt!! - w.startedAt) / 60_000).toInt()
            byWorkout[w.id].orEmpty().sortedBy { it.position }.forEachIndexed { i, s ->
                val ex = BaseExerciseLibrary.byUuid(s.exerciseId)
                rows += listOf(
                    date, title, minutes, ex?.nameEs ?: "Desconocido", ex?.id ?: s.exerciseId, i + 1, s.setType,
                    s.weightKg?.let(::number), s.reps, s.rir, s.rpe?.let(::number),
                )
            }
        }
        return Csv.write(rows)
    }

    /**
     * @param poundsIfUnknown Strong no indica la unidad: el usuario dice si su app estaba en libras.
     * @throws IllegalArgumentException si la cabecera no es de ningún formato conocido.
     */
    fun parse(text: String, zone: ZoneId, poundsIfUnknown: Boolean = false): WorkoutImport {
        val table = Csv.Table(Csv.parse(text))
        val format = when {
            table.has("exercise_id", "set_order", "date") -> CsvFormat.GYMAPP
            table.has("exercise_title", "start_time") -> CsvFormat.HEVY
            table.has("exercise name", "set order", "date") -> CsvFormat.STRONG
            else -> throw IllegalArgumentException("No se reconoce el archivo: se admiten CSV de GymApp, Strong y Hevy")
        }
        val unmatched = linkedMapOf<String, Int>()
        var skipped = 0
        // (clave del entreno) → título, inicio, fin, series
        data class Draft(val title: String, val start: Long, val end: Long?, val sets: MutableList<ImportedSet> = mutableListOf())
        val drafts = linkedMapOf<String, Draft>()

        for (r in table.records) {
            val c = when (format) {
                CsvFormat.GYMAPP -> Cols(
                    start = table.get(r, "date"), end = null, durationMin = table.get(r, "duration_min")?.toIntOrNull(),
                    title = table.get(r, "workout"), exercise = table.get(r, "exercise_id") ?: table.get(r, "exercise"),
                    exerciseLabel = table.get(r, "exercise"), setType = table.get(r, "set_type") ?: "working",
                    weightKg = num(table.get(r, "weight_kg")), reps = num(table.get(r, "reps"))?.roundToInt(), seconds = null,
                    rir = num(table.get(r, "rir"))?.roundToInt(), rpe = num(table.get(r, "rpe")),
                )
                CsvFormat.HEVY -> {
                    val lbs = num(table.get(r, "weight_lbs"))
                    Cols(
                        start = table.get(r, "start_time"), end = table.get(r, "end_time"), durationMin = null,
                        title = table.get(r, "title"), exercise = table.get(r, "exercise_title"), exerciseLabel = table.get(r, "exercise_title"),
                        setType = hevyType(table.get(r, "set_type")),
                        weightKg = num(table.get(r, "weight_kg")) ?: lbs?.let { it * KG_PER_LB },
                        reps = num(table.get(r, "reps"))?.roundToInt(), seconds = num(table.get(r, "duration_seconds"))?.roundToInt(),
                        rir = null, rpe = num(table.get(r, "rpe")),
                    )
                }
                CsvFormat.STRONG -> {
                    val w = num(table.get(r, "weight"))
                    val unitLb = table.get(r, "weight unit")?.lowercase()?.startsWith("lb") ?: poundsIfUnknown
                    Cols(
                        start = table.get(r, "date"), end = null, durationMin = strongDuration(table.get(r, "duration")),
                        title = table.get(r, "workout name"), exercise = table.get(r, "exercise name"), exerciseLabel = table.get(r, "exercise name"),
                        setType = strongType(table.get(r, "set order")),
                        weightKg = w?.let { if (unitLb) it * KG_PER_LB else it },
                        reps = num(table.get(r, "reps"))?.roundToInt(), seconds = num(table.get(r, "seconds"))?.roundToInt(),
                        rir = null, rpe = num(table.get(r, "rpe")),
                    )
                }
            }
            val start = c.start?.let { parseTime(it, zone) }
            val reps = c.reps?.takeIf { it > 0 } ?: c.seconds?.takeIf { it > 0 }
            if (start == null || c.exercise == null || reps == null || c.setType == null) {
                skipped++
                continue
            }
            val exercise = ExerciseAliases.resolve(c.exercise)
            if (exercise == null) {
                val label = c.exerciseLabel ?: c.exercise
                unmatched[label] = (unmatched[label] ?: 0) + 1
                continue
            }
            val title = c.title ?: "Entreno"
            val end = c.end?.let { parseTime(it, zone) } ?: c.durationMin?.let { start + it * 60_000L }
            val draft = drafts.getOrPut("$start|$title") { Draft(title, start, end) }
            draft.sets += ImportedSet(
                exercise, c.setType,
                c.weightKg?.takeIf { it > 0 }?.let { (it * 100).roundToInt() / 100.0 }, reps,
                c.rir?.takeIf { it in 0..10 }, c.rpe?.takeIf { it in 1.0..10.0 },
            )
        }

        val workouts = drafts.values.map { d ->
            ImportedWorkout(
                id = UUID.nameUUIDFromBytes("import:${d.start}:${d.title}".toByteArray()).toString(),
                title = d.title, startedAt = d.start,
                // Sin hora de fin: se estima en 3 min por serie para que cuente como entreno terminado
                endedAt = d.end?.takeIf { it > d.start } ?: (d.start + d.sets.size * 3 * 60_000L),
                sets = d.sets,
            )
        }.sortedBy { it.startedAt }
        return WorkoutImport(format, workouts, unmatched, skipped)
    }

    private data class Cols(
        val start: String?, val end: String?, val durationMin: Int?, val title: String?,
        val exercise: String?, val exerciseLabel: String?, val setType: String?,
        val weightKg: Double?, val reps: Int?, val seconds: Int?, val rir: Int?, val rpe: Double?,
    )

    const val KG_PER_LB = 0.45359237

    private fun num(s: String?): Double? = s?.replace(',', '.')?.toDoubleOrNull()

    private fun number(v: Double): String = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()

    /** Strong: "1", "2"… efectivas; "W" calentamiento; "D" drop set; "F" al fallo. */
    internal fun strongType(order: String?): String? = when (order?.trim()?.uppercase()) {
        null, "" -> null
        "W" -> "warmup"
        "D" -> "drop"
        "F" -> "failure"
        else -> if (order.trim().toIntOrNull() != null) "working" else null
    }

    internal fun hevyType(type: String?): String = when (type?.trim()?.lowercase()) {
        "warmup" -> "warmup"
        "dropset" -> "drop"
        "failure" -> "failure"
        else -> "working"
    }

    /** "1h 5m", "45m", "1h", "90s" → minutos. */
    internal fun strongDuration(s: String?): Int? {
        if (s.isNullOrBlank()) return null
        val h = Regex("(\\d+)\\s*h").find(s)?.groupValues?.get(1)?.toInt() ?: 0
        val m = Regex("(\\d+)\\s*m(?!s)").find(s)?.groupValues?.get(1)?.toInt() ?: 0
        val total = h * 60 + m
        return total.takeIf { it > 0 } ?: s.trim().toIntOrNull()
    }

    private val PATTERNS = listOf(
        "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm",
        "d MMM yyyy, HH:mm", "d MMM yyyy HH:mm", "MMM d, yyyy, h:mm a", "MMM d, yyyy h:mm a",
        "dd/MM/yyyy HH:mm", "dd/MM/yyyy, HH:mm",
    ).map { DateTimeFormatter.ofPattern(it, Locale.ENGLISH) }

    /** Fecha y hora local (o ISO con desfase) → epoch ms. */
    internal fun parseTime(s: String, zone: ZoneId): Long? {
        val t = s.trim()
        try {
            return OffsetDateTime.parse(t).toInstant().toEpochMilli()
        } catch (_: DateTimeParseException) {
        }
        for (f in PATTERNS) {
            try {
                return LocalDateTime.parse(t, f).atZone(zone).toInstant().toEpochMilli()
            } catch (_: DateTimeParseException) {
            }
        }
        return null
    }
}
