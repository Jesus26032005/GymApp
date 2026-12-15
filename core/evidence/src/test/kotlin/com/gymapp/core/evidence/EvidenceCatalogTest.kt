package com.gymapp.core.evidence

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EvidenceCatalogTest {

    @Test
    fun codesAreUnique() {
        val codes = EvidenceCatalog.rules.map { it.code }
        assertEquals(codes.size, codes.toSet().size)
    }

    @Test
    fun everyRuleHasCitation() {
        assertTrue(EvidenceCatalog.rules.all { it.citation.isNotBlank() && it.statementEs.isNotBlank() })
    }

    /** El catálogo Kotlin y el seed de Supabase deben contener exactamente los mismos códigos. */
    @Test
    fun matchesSupabaseSeed() {
        val seed = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "supabase/seed.sql") }
            .first { it.exists() }
            .readText()
        val seedCodes = Regex("""\('([A-Z0-9_]+)',\s*'""").findAll(
            seed.substringAfter("insert into public.evidence_rule").substringBefore("on conflict"),
        ).map { it.groupValues[1] }.toSet()
        assertEquals(EvidenceCatalog.rules.map { it.code }.toSet(), seedCodes)
    }
}
