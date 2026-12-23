package com.gymapp.feature.about

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LegalParserTest {
    @Test
    fun parsesHeadingsParagraphsAndBullets() {
        val blocks = parseLegal(
            """
            # Título

            Primera línea
            sigue el párrafo.

            ## Sección
            - uno
            - **dos**
            Otro párrafo.
            """.trimIndent(),
        )
        assertEquals(
            listOf(
                LegalBlock.Heading("Título", 1),
                LegalBlock.Paragraph("Primera línea sigue el párrafo."),
                LegalBlock.Heading("Sección", 2),
                LegalBlock.Bullet("uno"),
                LegalBlock.Bullet("**dos**"),
                LegalBlock.Paragraph("Otro párrafo."),
            ),
            blocks,
        )
    }

    /** Los documentos que la app empaqueta (docs/legal) existen y cubren lo que exige PLAN.md §9. */
    @Test
    fun bundledDocumentsCoverTheEssentials() {
        val dir = listOf(File("../docs/legal"), File("docs/legal")).first { it.isDirectory }
        val privacy = File(dir, "privacidad.md").readText()
        listOf("Qué datos", "Dónde se guardan", "Con quién", "Tus derechos", "Edad mínima", "Borrar mi cuenta").forEach {
            assertTrue(it in privacy, "Falta «$it» en la política de privacidad")
        }
        assertTrue("No sustituye" in File(dir, "terminos.md").readText())
        listOf(privacy, File(dir, "terminos.md").readText()).forEach { assertTrue(parseLegal(it).first() is LegalBlock.Heading) }
    }
}
