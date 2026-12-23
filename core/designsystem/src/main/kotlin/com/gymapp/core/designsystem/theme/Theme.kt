package com.gymapp.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val GymColorScheme = darkColorScheme(
    primary = GymTokens.Primary,
    onPrimary = GymTokens.OnPrimary,
    primaryContainer = GymTokens.Primary.copy(alpha = 0.16f),
    onPrimaryContainer = GymTokens.Primary,
    secondary = GymTokens.Teal,
    onSecondary = GymTokens.OnPrimary,
    tertiary = GymTokens.Coral,
    onTertiary = GymTokens.OnPrimary,
    background = GymTokens.Bg,
    onBackground = GymTokens.Text,
    surface = GymTokens.Surface,
    onSurface = GymTokens.Text,
    surfaceVariant = GymTokens.Surface2,
    onSurfaceVariant = GymTokens.Text2,
    surfaceContainer = GymTokens.Surface,
    surfaceContainerHigh = GymTokens.Surface2,
    outline = GymTokens.BorderStrong,
    outlineVariant = GymTokens.Border,
    error = Color(0xFFFF5A5F),
    onError = GymTokens.OnPrimary,
)

/** Radios de los diseños: 12 (chips/campos), 16 (tarjetas de lista), 20 (tarjetas grandes). */
val GymShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Espaciado en múltiplos de 4 dp. */
object GymSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    /** Margen lateral de pantalla en los diseños. */
    val screen = 20.dp
}

/** La app es solo tema oscuro (decisión de diseño de la Fase -1). */
@Composable
fun GymTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalGymColors provides GymExtendedColors()) {
        MaterialTheme(
            colorScheme = GymColorScheme,
            typography = GymTypography,
            shapes = GymShapes,
            content = content,
        )
    }
}

object GymTheme {
    val extended: GymExtendedColors
        @Composable @ReadOnlyComposable get() = LocalGymColors.current
}
