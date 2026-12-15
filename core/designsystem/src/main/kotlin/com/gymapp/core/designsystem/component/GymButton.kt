package com.gymapp.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.gymapp.core.designsystem.theme.GymTheme
import com.gymapp.core.designsystem.theme.GymTokens

/** Variantes del componente Figma `Button` (Tipo=Primario/Secundario/Oscuro). */
enum class GymButtonVariant { Primary, Secondary, Dark }

/** Botón de 52 dp (objetivo táctil ≥ 48 dp). */
@Composable
fun GymButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: GymButtonVariant = GymButtonVariant.Primary,
    enabled: Boolean = true,
) {
    val (container, content) = when (variant) {
        GymButtonVariant.Primary -> GymTokens.Primary to GymTokens.OnPrimary
        GymButtonVariant.Secondary -> GymTokens.Surface2 to GymTokens.Text
        GymButtonVariant.Dark -> GymTokens.OnPrimary to GymTokens.Primary
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
        border = if (variant == GymButtonVariant.Secondary) BorderStroke(1.dp, GymTokens.Border) else null,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Preview
@Composable
private fun GymButtonPreview() = GymTheme {
    GymButton("Continuar", onClick = {}, modifier = Modifier.fillMaxWidth())
}
