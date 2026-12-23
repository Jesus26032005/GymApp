package com.gymapp.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertTrue

/** Contraste WCAG 2.1 de los tokens: texto ≥ 4,5:1 (AA) y bordes de controles ≥ 3:1 (1.4.11). */
class ContrastTest {
    private fun channel(c: Float) = if (c <= 0.03928f) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    private fun luminance(c: Color) = 0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)
    private fun ratio(a: Color, b: Color): Double {
        val (hi, lo) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    private val backgrounds = mapOf("Bg" to GymTokens.Bg, "Surface" to GymTokens.Surface, "Surface2" to GymTokens.Surface2)

    @Test
    fun everyTextColorPassesAaOnEverySurface() {
        val texts = mapOf(
            "Text" to GymTokens.Text, "Text2" to GymTokens.Text2, "Text3" to GymTokens.Text3,
            "Primary" to GymTokens.Primary, "Coral" to GymTokens.Coral, "Teal" to GymTokens.Teal,
            "Amber" to GymTokens.Amber, "Error" to Color(0xFFFF5A5F),
        )
        texts.forEach { (t, fg) ->
            backgrounds.forEach { (b, bg) ->
                val r = ratio(fg, bg)
                assertTrue(r >= 4.5, "$t sobre $b: %.2f:1 (mínimo 4,5:1)".format(r))
            }
        }
        assertTrue(ratio(GymTokens.OnPrimary, GymTokens.Primary) >= 4.5, "Texto de botón primario")
    }

    @Test
    fun controlBordersAreVisible() {
        backgrounds.forEach { (b, bg) ->
            val r = ratio(GymTokens.BorderStrong, bg)
            assertTrue(r >= 3.0, "BorderStrong sobre $b: %.2f:1 (mínimo 3:1)".format(r))
        }
    }
}
