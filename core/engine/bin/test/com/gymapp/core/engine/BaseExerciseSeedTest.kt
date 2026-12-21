package com.gymapp.core.engine

import com.gymapp.core.engine.library.BaseExerciseLibrary
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BaseExerciseSeedTest {

    private val seed: String by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "supabase/seed_base_exercises.sql") }
            .first { it.exists() }
            .readText()
    }

    /** Si falla: ejecutar `python3 -I tools/base_exercises/gen_seed.py` y subir el SQL regenerado. */
    @Test
    fun seedContainsEveryBaseExerciseWithItsStableUuid() {
        val all = BaseExerciseLibrary.all + BaseExerciseLibrary.balance
        all.forEach { ex ->
            val uuid = BaseExerciseLibrary.uuidOf(ex.id)
            assertTrue("('$uuid', '${ex.nameEs.replace("'", "''")}'" in seed, "Falta ${ex.nameEs} ($uuid) en el seed")
            assertEquals(ex, BaseExerciseLibrary.byUuid(uuid))
        }
        assertEquals(all.size, Regex("insert into public\\.exercise \\(").findAll(seed).count())
    }

    @Test
    fun uuidsAreStable() {
        // Valor publicado en Supabase: cambiarlo rompería las rutinas y series ya sincronizadas
        assertEquals("42f085ad-ae4d-33bc-a6ae-28d9577e832e", BaseExerciseLibrary.uuidOf("base:back_squat"))
    }
}
