package com.gymapp.core.designsystem.component

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.gymapp.core.designsystem.theme.GymTokens

/** Cómo anuncia el lector de pantalla un chip. */
enum class GymChipKind {
    /** Varios a la vez (equipamiento, lesiones): «casilla, marcada». */
    Checkbox,
    /** Uno de un grupo (objetivo, RIR): «botón de opción, seleccionado». Pon el grupo en `Modifier.selectableGroup()`. */
    Radio,
    /** Una acción con aspecto de chip («Editar», «Saltar»): «botón». */
    Action,
}

/** Componente Figma `Chip` (Estado=Seleccionado/Normal). Zona táctil mínima de 48 dp (la pone Surface). */
@Composable
fun GymChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: GymChipKind = GymChipKind.Checkbox,
    /** Lo que dice el lector de pantalla si la etiqueta es un símbolo («↑», «✕»). */
    description: String? = null,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.semantics {
            when (kind) {
                GymChipKind.Checkbox -> {
                    role = Role.Checkbox
                    toggleableState = ToggleableState(selected)
                }
                GymChipKind.Radio -> {
                    role = Role.RadioButton
                    this.selected = selected
                }
                GymChipKind.Action -> role = Role.Button
            }
            if (description != null) contentDescription = description
        },
        shape = RoundedCornerShape(18.dp),
        color = if (selected) GymTokens.Primary else GymTokens.Surface2,
        contentColor = if (selected) GymTokens.OnPrimary else GymTokens.Text,
        border = if (selected) null else BorderStroke(1.dp, GymTokens.Border),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .then(if (description != null) Modifier.clearAndSetSemantics { } else Modifier),
        )
    }
}
