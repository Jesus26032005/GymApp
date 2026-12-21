package com.gymapp.core.engine

import com.gymapp.core.engine.library.BaseExerciseLibrary
import com.gymapp.core.engine.library.ExerciseAliases
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ExerciseAliasesTest {
    @Test
    fun everyAliasPointsToAnExistingExercise() {
        ExerciseAliases.aliasedIds.forEach { assertNotNull(BaseExerciseLibrary.byId(it), it) }
    }

    @Test
    fun resolvesStrongHevySpanishNamesAndIds() {
        assertEquals("base:bench_press", ExerciseAliases.resolve("Bench Press (Barbell)")?.id)
        assertEquals("base:lat_pulldown", ExerciseAliases.resolve("Lat Pulldown (Cable)")?.id)
        assertEquals("base:cable_pushdown", ExerciseAliases.resolve("Triceps Pushdown (Cable - Straight Bar)")?.id)
        assertEquals("base:push_up", ExerciseAliases.resolve("Push-Up")?.id)
        assertEquals("base:back_squat", ExerciseAliases.resolve("sentadilla trasera con barra")?.id)
        assertEquals("base:deadlift", ExerciseAliases.resolve("base:deadlift")?.id)
    }

    @Test
    fun doesNotGuessUnknownExercises() {
        assertNull(ExerciseAliases.resolve("Zercher Squat (Barbell)"))
        assertNull(ExerciseAliases.resolve(""))
    }
}
