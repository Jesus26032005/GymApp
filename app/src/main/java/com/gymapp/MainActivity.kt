package com.gymapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.gymapp.core.designsystem.component.EvidenceBadge
import com.gymapp.core.designsystem.component.GymButton
import com.gymapp.core.designsystem.component.GymButtonVariant
import com.gymapp.core.designsystem.component.GymChip
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme
import com.gymapp.core.engine.SplitSelector
import com.gymapp.core.evidence.EvidenceCatalog

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { GymTheme { DesignSystemShowcase() } }
    }
}

/**
 * Pantalla temporal de la Fase 0: muestra el design system y una salida real del motor
 * para comprobar que módulos y tokens están bien conectados. Se sustituye en la Fase 1.
 */
@Composable
fun DesignSystemShowcase() {
    var days by remember { mutableIntStateOf(4) }
    val split = SplitSelector.select(days)
    val rule = EvidenceCatalog.get(EvidenceCatalog.FREQ_2X)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(GymSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.lg),
    ) {
        Text("GymApp", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Text("Fase 0 · Design system", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Text("DÍAS POR SEMANA", style = MaterialTheme.typography.labelSmall, color = GymTheme.extended.textTertiary)
        Row(horizontalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
            (SplitSelector.MIN_DAYS..SplitSelector.MAX_DAYS).forEach { d ->
                GymChip(label = d.toString(), selected = d == days, onClick = { days = d })
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
                .padding(GymSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(GymSpacing.sm),
        ) {
            Text(split.name, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            split.days.forEach {
                Text("• ${it.name}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
                EvidenceBadge(rule.level)
                Text(rule.statementEs, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        GymButton("Primario", onClick = {}, modifier = Modifier.fillMaxWidth())
        GymButton("Secundario", onClick = {}, variant = GymButtonVariant.Secondary, modifier = Modifier.fillMaxWidth())
        GymButton("Oscuro", onClick = {}, variant = GymButtonVariant.Dark, modifier = Modifier.fillMaxWidth())
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ShowcasePreview() = GymTheme { DesignSystemShowcase() }
