package com.gymapp.core.data.transfer

import com.gymapp.core.data.db.BodyMeasurementEntity
import com.gymapp.core.data.db.WorkoutEntity
import com.gymapp.core.data.db.WorkoutSetEntity
import com.gymapp.core.engine.library.BaseExerciseLibrary
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CsvTransferTest {
    private val zone = ZoneId.of("Europe/Madrid")
    private fun at(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun csvHandlesQuotesNewlinesSemicolonsAndBom() {
        val text = "﻿a;b;c\r\n\"x;1\";\"dice \"\"hola\"\"\";\"dos\nlíneas\"\n\n"
        assertEquals(listOf(listOf("a", "b", "c"), listOf("x;1", "dice \"hola\"", "dos\nlíneas")), Csv.parse(text))
        val written = Csv.write(listOf(listOf("=SUMA(A1)", "a,b", -5)))
        assertEquals("'=SUMA(A1),\"a,b\",-5\r\n", written) // sin fórmulas ejecutables al abrirlo en una hoja
    }

    @Test
    fun importsStrongWithWarmupsPoundsAndUnknownExercises() {
        val strong = """
            Date;Workout Name;Duration;Exercise Name;Set Order;Weight;Reps;Distance;Seconds;Notes;Workout Notes;RPE
            2026-11-02 18:00:00;Pecho;1h 5m;Bench Press (Barbell);W;20;10;0;0;;;
            2026-11-02 18:00:00;Pecho;1h 5m;Bench Press (Barbell);1;60;8;0;0;;;8
            2026-11-02 18:00:00;Pecho;1h 5m;Plank;1;0;;0;45;;;
            2026-11-02 18:00:00;Pecho;1h 5m;Zercher Squat (Barbell);1;80;5;0;0;;;
            2026-11-02 18:00:00;Pecho;1h 5m;Running;1;0;0;5;0;;;
        """.trimIndent()
        val kg = WorkoutCsv.parse(strong, zone)
        assertEquals(CsvFormat.STRONG, kg.format)
        val w = kg.workouts.single()
        assertEquals(at("2026-11-02T18:00:00"), w.startedAt)
        assertEquals(w.startedAt + 65 * 60_000L, w.endedAt)
        assertEquals(listOf("warmup", "working", "working"), w.sets.map { it.setType })
        assertEquals(60.0, w.sets[1].weightKg)
        assertEquals(8.0, w.sets[1].rpe)
        assertEquals(45, w.sets[2].reps) // plancha: segundos como repeticiones
        assertEquals(mapOf("Zercher Squat (Barbell)" to 1), kg.unmatched)
        assertEquals(1, kg.skippedRows) // carrera por distancia

        val lb = WorkoutCsv.parse(strong, zone, poundsIfUnknown = true)
        assertEquals(27.22, lb.workouts.single().sets[1].weightKg) // 60 lb
        assertEquals(w.id, lb.workouts.single().id) // mismo entreno: reimportar no duplica
    }

    @Test
    fun importsHevy() {
        val hevy = """
            "title","start_time","end_time","description","exercise_title","superset_id","exercise_notes","set_index","set_type","weight_kg","reps","distance_km","duration_seconds","rpe"
            "Pierna","2 Nov 2026, 18:00","2 Nov 2026, 19:10","","Squat (Barbell)","","","0","warmup","40","8","","",""
            "Pierna","2 Nov 2026, 18:00","2 Nov 2026, 19:10","","Squat (Barbell)","","","1","normal","100","5","","","8.5"
            "Pierna","2 Nov 2026, 18:00","2 Nov 2026, 19:10","","Leg Extension (Machine)","","","0","dropset","40","12","","",""
        """.trimIndent()
        val r = WorkoutCsv.parse(hevy, zone)
        assertEquals(CsvFormat.HEVY, r.format)
        val w = r.workouts.single()
        assertEquals(at("2026-11-02T19:10:00"), w.endedAt)
        assertEquals(listOf("warmup", "working", "drop"), w.sets.map { it.setType })
        assertEquals("base:back_squat", w.sets[1].exercise.id)
    }

    @Test
    fun ownFormatRoundTrips() {
        val start = at("2026-12-01T19:00:00")
        val workouts = listOf(
            WorkoutEntity("w1", "d1", startedAt = start, endedAt = start + 50 * 60_000L, updatedAt = 0),
            WorkoutEntity("w2", null, startedAt = start + 1, endedAt = null, updatedAt = 0), // en curso: no se exporta
        )
        val bench = BaseExerciseLibrary.uuidOf("base:bench_press")
        val sets = listOf(
            WorkoutSetEntity("s1", "w1", bench, 0, weightKg = 62.5, reps = 8, rir = 2, updatedAt = 0),
            WorkoutSetEntity("s2", "w1", bench, 1, weightKg = 62.5, reps = 7, rir = 1, updatedAt = 0),
        )
        val csv = WorkoutCsv.export(workouts, sets, mapOf("d1" to "Torso A"), zone)
        assertTrue(csv.startsWith(WorkoutCsv.HEADER.joinToString(",")))
        val back = WorkoutCsv.parse(csv, zone)
        assertEquals(CsvFormat.GYMAPP, back.format)
        val w = back.workouts.single()
        assertEquals("Torso A", w.title)
        assertEquals(start + 50 * 60_000L, w.endedAt)
        assertEquals(listOf(8, 7), w.sets.map { it.reps })
        assertEquals(listOf(2, 1), w.sets.map { it.rir })
    }

    @Test
    fun rejectsUnknownFiles() {
        assertFailsWith<IllegalArgumentException> { WorkoutCsv.parse("foo,bar\n1,2", zone) }
    }

    @Test
    fun strongHelpers() {
        assertEquals(65, WorkoutCsv.strongDuration("1h 5m"))
        assertEquals(45, WorkoutCsv.strongDuration("45m"))
        assertNull(WorkoutCsv.strongType("Rest Timer"))
        assertEquals("failure", WorkoutCsv.strongType("F"))
    }

    @Test
    fun measurementsRoundTripAndDropTypos() {
        val rows = listOf(
            BodyMeasurementEntity("a", "2026-12-01", weightKg = 80.5, waistCm = 88.0, updatedAt = 0),
            BodyMeasurementEntity("b", "2026-12-08", weightKg = 80.1, armCm = 36.5, updatedAt = 0, deletedAt = 5), // borrada
        )
        val csv = MeasurementCsv.export(rows)
        val (back, skipped) = MeasurementCsv.parse(csv + "2026-12-09,805,,,,,,\nnada,1,,,,,,\n", now = 1)
        assertEquals(listOf("2026-12-01"), back.map { it.measuredOn }) // 805 kg es un error de tecleo
        assertEquals(80.5, back.single().weightKg)
        assertEquals(88.0, back.single().waistCm)
        assertEquals(2, skipped)
    }
}
