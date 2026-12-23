package com.gymapp.feature.common

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.gymapp.core.designsystem.component.EvidenceBadge
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme
import com.gymapp.core.evidence.EvidenceCatalog
import com.gymapp.core.model.EvidenceRule

/**
 * Botón "¿Por qué?" (PLAN.md §2.2 y §2 punto 12): abre las reglas que justifican una sugerencia,
 * con su nivel de evidencia, la cita y el enlace a la fuente. No se muestra si no hay reglas conocidas.
 */
@Composable
fun WhyButton(ruleCodes: Collection<String>, about: String? = null, modifier: Modifier = Modifier) {
    val rules = remember(ruleCodes) { EvidenceCatalog.rulesFor(ruleCodes) }
    if (rules.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    TextButton(
        onClick = { open = true },
        modifier = modifier.semantics { contentDescription = "¿Por qué?" + (about?.let { " $it" } ?: "") + ": ver las fuentes" },
    ) {
        // El botón ya lleva la descripción completa: el texto no se lee otra vez
        Text("¿Por qué?", style = MaterialTheme.typography.labelMedium, color = GymTheme.extended.evidence, modifier = Modifier.clearAndSetSemantics { })
    }
    if (open) WhySheet(rules, about, onDismiss = { open = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WhySheet(rules: List<EvidenceRule>, about: String?, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = GymSpacing.screen)
                .padding(bottom = GymSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(GymSpacing.md),
        ) {
            Text("¿Por qué?", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
            about?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            rules.forEachIndexed { i, rule ->
                if (i > 0) HorizontalDivider(color = GymTheme.extended.surface2)
                RuleBlock(rule)
            }
            Text(
                "GymApp no sustituye el consejo médico ni el de un profesional del ejercicio.",
                style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.textTertiary,
            )
        }
    }
}

/** Una regla con su nivel, explicación del nivel, cita y enlace (también se usa en la pantalla de fuentes). */
@Composable
fun RuleBlock(rule: EvidenceRule) {
    val uri = LocalUriHandler.current
    Column(verticalArrangement = Arrangement.spacedBy(GymSpacing.xs)) {
        Text(rule.statementEs, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
            EvidenceBadge(rule.level)
            Text(
                EvidenceCatalog.levelExplanationEs(rule.level),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text("Fuente: ${rule.citation}", style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.textTertiary)
        rule.url?.let { url ->
            // Solo enlaces https del catálogo (código de la app, no datos de usuario)
            if (url.startsWith("https://")) {
                TextButton(onClick = { runCatching { uri.openUri(url) } }) {
                    Text("Abrir la fuente ↗", style = MaterialTheme.typography.labelMedium, color = GymTheme.extended.evidence)
                }
            }
        }
    }
}
