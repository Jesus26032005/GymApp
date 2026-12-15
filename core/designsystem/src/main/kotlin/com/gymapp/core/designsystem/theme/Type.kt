package com.gymapp.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Escala tipográfica de los diseños (Inter en Figma).
 * TODO(Fase 1): empaquetar Inter (licencia OFL) en res/font y sustituir [GymFont].
 */
val GymFont: FontFamily = FontFamily.Default

private fun style(size: Int, weight: FontWeight, line: Int = (size * 1.3).toInt(), spacing: Double = 0.0) =
    TextStyle(fontFamily = GymFont, fontSize = size.sp, fontWeight = weight, lineHeight = line.sp, letterSpacing = spacing.em)

val GymTypography = Typography(
    displaySmall = style(36, FontWeight.ExtraBold, 40),
    headlineMedium = style(26, FontWeight.Bold, 32),
    headlineSmall = style(24, FontWeight.Bold, 30),
    titleLarge = style(20, FontWeight.Bold, 26),
    titleMedium = style(16, FontWeight.SemiBold, 22),
    titleSmall = style(15, FontWeight.SemiBold, 20),
    bodyLarge = style(15, FontWeight.Normal, 21),
    bodyMedium = style(14, FontWeight.Normal, 20),
    bodySmall = style(12, FontWeight.Normal, 16),
    labelLarge = style(16, FontWeight.SemiBold, 20),
    labelMedium = style(13, FontWeight.SemiBold, 18),
    labelSmall = style(11, FontWeight.SemiBold, 14, spacing = 0.06),
)
