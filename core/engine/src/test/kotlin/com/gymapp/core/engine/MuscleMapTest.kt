package com.gymapp.core.engine

import com.gymapp.core.engine.library.BaseExerciseLibrary
import com.gymapp.core.engine.stats.LoggedSet
import com.gymapp.core.engine.stats.MuscleLevel
import com.gymapp.core.engine.stats.MuscleMap
import com.gymapp.core.engine.stats.TrainingStats
import com.gymapp.core.model.MuscleGroup
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MuscleMapTest {
    private val zone = ZoneId.of("Europe/Madrid")
    private val bench = BaseExerciseLibrary.byId("base:bench_press")!!
    private fun at(date: String) = LocalDate.parse(date).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
    private fun sets(w: String, date: String, n: Int) = List(n) { LoggedSet(w, at(date), bench, 60.0, 8) }

    // Lunes 14 a domingo 20 de diciembre de 2026; "hoy" es el jueves 17
    private val now = at("2026-12-17")
    private val weekStart = TrainingStats.weekStart(now, zone)

    @Test
    fun colorsBySetsAgainstTarget() {
        val log = sets("a", "2026-12-14", 6) + sets("b", "2026-12-16", 6) // 12 series de pecho en 2 sesiones
        val map = MuscleMap.week(log, weekStart, now, zone, target = 12.0, minimum = 10.0).associateBy { it.muscle }
        val chest = map.getValue(MuscleGroup.CHEST)
        assertEquals(12.0, chest.sets)
        assertEquals(MuscleLevel.TARGET_MET, chest.level)
        assertEquals(2, chest.sessions)
        assertFalse(chest.belowFrequency)
        assertEquals(1, chest.daysSinceLast)
        // Tríceps y hombros son secundarios del press: 0,5 por serie
        assertEquals(6.0, map.getValue(MuscleGroup.TRICEPS).sets)
        assertEquals(MuscleLevel.BELOW_MINIMUM, map.getValue(MuscleGroup.TRICEPS).level)
        assertEquals(MuscleLevel.NONE, map.getValue(MuscleGroup.QUADS).level)
        assertNull(map.getValue(MuscleGroup.QUADS).daysSinceLast)
        assertFalse(map.getValue(MuscleGroup.QUADS).belowFrequency) // sin entrenar: no se repite el aviso
        assertEquals("0 series esta semana · sin entrenar todavía", MuscleMap.describe(map.getValue(MuscleGroup.QUADS)))
    }

    @Test
    fun lastWeekDoesNotCountButSetsTheLastTimeTrained() {
        val log = sets("old", "2026-12-10", 10) + sets("a", "2026-12-15", 4)
        val chest = MuscleMap.week(log, weekStart, now, zone, target = null, minimum = null).first { it.muscle == MuscleGroup.CHEST }
        assertEquals(4.0, chest.sets) // la semana anterior no cuenta
        assertEquals(MuscleLevel.BELOW_MINIMUM, chest.level) // objetivo por defecto: 10
        assertTrue(chest.belowFrequency) // 1 sesión de 2
        assertEquals("4 series esta semana · 1 de 2 sesiones · hace 2 días", MuscleMap.describe(chest))
    }
}
