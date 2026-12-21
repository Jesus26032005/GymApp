package com.gymapp.feature.common

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme
import com.gymapp.core.evidence.EvidenceCatalog
import com.gymapp.core.model.EvidenceLevel

/** "¿En qué se basa GymApp?": todas las reglas del motor, agrupadas por nivel de evidencia. */
@Composable
fun SourcesScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(GymSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.lg),
    ) {
        TextButton(onClick = onBack) { Text("← Volver", color = GymTheme.extended.evidence) }
        Text("¿En qué se basa GymApp?", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Text(
            "Cada recomendación de la app sale de estas reglas. Cada una indica su nivel de evidencia: " +
                "si la evidencia es baja, lo decimos. Nunca presentamos una opinión como ciencia.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        EvidenceLevel.entries.forEach { level ->
            val rules = EvidenceCatalog.rules.filter { it.level == level }
            if (rules.isEmpty()) return@forEach
            Text(
                "EVIDENCIA ${level.labelEs.uppercase()} · ${rules.size}",
                style = MaterialTheme.typography.labelSmall, color = GymTheme.extended.textTertiary,
            )
            rules.forEach { rule ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
                        .padding(GymSpacing.lg),
                ) { RuleBlock(rule) }
            }
        }
        Text(
            "GymApp no sustituye el consejo médico ni el de un profesional del ejercicio.",
            style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.textTertiary,
        )
    }
}
