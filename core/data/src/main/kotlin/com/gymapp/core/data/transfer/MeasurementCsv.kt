package com.gymapp.core.data.transfer

import com.gymapp.core.data.db.BodyMeasurementEntity
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.UUID

/** Medidas corporales en CSV: una fila por día, en kg, % y cm. */
object MeasurementCsv {
    val HEADER = listOf("date", "weight_kg", "body_fat_pct", "waist_cm", "hip_cm", "chest_cm", "arm_cm", "thigh_cm")

    fun export(rows: List<BodyMeasurementEntity>): String = Csv.write(
        listOf(HEADER) + rows.filter { it.deletedAt == null }.sortedBy { it.measuredOn }.map {
            listOf(it.measuredOn, it.weightKg, it.bodyFatPct, it.waistCm, it.hipCm, it.chestCm, it.armCm, it.thighCm)
        },
    )

    /** Filas válidas (ids estables por fecha: reimportar sustituye en vez de duplicar) y número de filas omitidas. */
    fun parse(text: String, now: Long): Pair<List<BodyMeasurementEntity>, Int> {
        val table = Csv.Table(Csv.parse(text))
        require(table.has("date") && table.header.any { it in HEADER.drop(1) }) {
            "No se reconoce el archivo: se espera la cabecera ${HEADER.joinToString(",")}"
        }
        var skipped = 0
        val rows = table.records.mapNotNull { r ->
            val date = try { table.get(r, "date")?.let { LocalDate.parse(it.take(10)) } } catch (_: DateTimeParseException) { null }
            fun v(name: String) = table.get(r, name)?.replace(',', '.')?.toDoubleOrNull()
            val row = date?.let {
                BodyMeasurementEntity(
                    id = UUID.nameUUIDFromBytes("import-measure:$it".toByteArray()).toString(), measuredOn = it.toString(),
                    weightKg = v("weight_kg")?.takeIf { x -> x in 20.0..400.0 }, bodyFatPct = v("body_fat_pct")?.takeIf { x -> x in 2.0..75.0 },
                    waistCm = v("waist_cm")?.takeIf(::cm), hipCm = v("hip_cm")?.takeIf(::cm), chestCm = v("chest_cm")?.takeIf(::cm),
                    armCm = v("arm_cm")?.takeIf(::cm), thighCm = v("thigh_cm")?.takeIf(::cm), updatedAt = now,
                )
            }
            if (row == null || listOf(row.weightKg, row.bodyFatPct, row.waistCm, row.hipCm, row.chestCm, row.armCm, row.thighCm).all { it == null }) {
                skipped++
                null
            } else {
                row
            }
        }
        return rows to skipped
    }

    private fun cm(x: Double) = x in 10.0..300.0
}
