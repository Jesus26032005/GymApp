package com.gymapp.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Tokens de color: espejo exacto de la colección de variables "GymApp/Color" en Figma
 * (archivo "GymApp — Diseños de referencia (Fase -1)").
 */
object GymTokens {
    val Bg = Color(0xFF0E0F12)
    val Surface = Color(0xFF17191E)
    val Surface2 = Color(0xFF20232A)
    val Border = Color(0xFF2A2E37)
    val Text = Color(0xFFF4F5F7)
    val Text2 = Color(0xFFA0A6B1)
    val Text3 = Color(0xFF6B7280)
    val Primary = Color(0xFFC6F432)
    val OnPrimary = Color(0xFF0E0F12)
    val Coral = Color(0xFFFF6B4A)
    val Teal = Color(0xFF3DD6C4)
    val Amber = Color(0xFFFFB547)
}

/** Colores semánticos que Material 3 no cubre. */
@Immutable
data class GymExtendedColors(
    val surface2: Color = GymTokens.Surface2,
    val textTertiary: Color = GymTokens.Text3,
    /** Evidencia científica y banners informativos. */
    val evidence: Color = GymTokens.Teal,
    /** Aviso o valor por debajo del mínimo recomendado. */
    val warning: Color = GymTokens.Amber,
    /** Récords personales y rachas. */
    val record: Color = GymTokens.Coral,
)

val LocalGymColors = staticCompositionLocalOf { GymExtendedColors() }
