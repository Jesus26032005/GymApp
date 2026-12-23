package com.gymapp.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import com.gymapp.core.designsystem.theme.GymTokens

/**
 * Botón «−» / «+» para pesos y repeticiones: 56 dp (se usa con las manos sudadas y entre series)
 * y con una descripción hablada, p. ej. «Subir peso», en vez del símbolo.
 */
@Composable
fun GymStepButton(symbol: String, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .size(56.dp)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick { onClick(); true }
            },
        shape = RoundedCornerShape(16.dp),
        color = GymTokens.Surface2,
        contentColor = GymTokens.Text,
        border = BorderStroke(1.dp, GymTokens.Border),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(symbol, style = MaterialTheme.typography.titleLarge)
        }
    }
}
