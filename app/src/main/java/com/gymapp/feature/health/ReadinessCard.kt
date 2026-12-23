package com.gymapp.feature.health

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.gymapp.core.data.DataContainer
import com.gymapp.core.data.health.HealthAvailability
import com.gymapp.core.designsystem.component.GymButton
import com.gymapp.core.designsystem.component.GymButtonVariant
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme
import com.gymapp.core.engine.readiness.Readiness
import com.gymapp.core.engine.readiness.ReadinessResult
import com.gymapp.feature.common.WhyButton
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed interface ReadinessUi {
    /** Sin Health Connect en el móvil, o la persona no quiere conectarlo. */
    data object Hidden : ReadinessUi
    data object Invite : ReadinessUi
    data object NoData : ReadinessUi
    data class Ready(val result: ReadinessResult) : ReadinessUi
}

class ReadinessState(val ui: ReadinessUi, val refresh: () -> Unit) {
    val result: ReadinessResult? get() = (ui as? ReadinessUi.Ready)?.result
}

/** Lee Health Connect al abrir la pantalla y al volver a ella (p. ej. tras conceder permisos). */
@Composable
fun rememberReadiness(container: DataContainer): ReadinessState {
    var tick by remember { mutableIntStateOf(0) }
    var ui by remember { mutableStateOf<ReadinessUi>(ReadinessUi.Hidden) }
    val hidden by container.training.healthPromptHidden.collectAsState()
    LifecycleResumeEffect(Unit) {
        tick++
        onPauseOrDispose { }
    }
    LaunchedEffect(tick, hidden) {
        val health = container.health
        ui = when {
            health.availability() != HealthAvailability.AVAILABLE -> ReadinessUi.Hidden
            health.granted().isEmpty() -> if (hidden) ReadinessUi.Hidden else ReadinessUi.Invite
            else -> health.readRecovery()?.let { Readiness.compute(it) }?.let { ReadinessUi.Ready(it) } ?: ReadinessUi.NoData
        }
    }
    return remember(ui) { ReadinessState(ui) { tick++ } }
}

/** Tarjeta de recuperación en «Entrenar» (PLAN.md §3.3). */
@Composable
fun ReadinessCard(container: DataContainer, state: ReadinessState) {
    val scope = rememberCoroutineScope()
    val normalDay by container.training.normalDay.collectAsState()
    val today = LocalDate.now().toString()
    val connect = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { state.refresh() }

    when (val ui = state.ui) {
        ReadinessUi.Hidden -> Unit
        ReadinessUi.Invite -> Box {
            Text("Ajusta el entreno a tu recuperación", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "Con Health Connect, GymApp lee tu sueño, tu variabilidad de la frecuencia cardiaca (VFC) y tu pulso en reposo " +
                    "para proponerte menos series los días que te has recuperado peor. Solo se guarda la puntuación del día, " +
                    "nunca tus datos de salud.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            GymButton("Conectar Health Connect", onClick = { container.health.connectRequested(); connect.launch(container.health.readPermissions + DebugHealth.writePermissions) }, variant = GymButtonVariant.Secondary, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { container.training.hideHealthPrompt() }) { Text("Ahora no", color = GymTheme.extended.textTertiary) }
        }
        ReadinessUi.NoData -> Box {
            Text("Recuperación", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "No hay datos de sueño de anoche en Health Connect. Si usas un reloj o una app de sueño, revisa que comparta sus datos con Health Connect.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DebugSeedButton(container, state)
        }
        is ReadinessUi.Ready -> {
            val r = ui.result
            val normal = normalDay == today
            Box {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Recuperación de hoy", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            "${r.score} / 100",
                            style = MaterialTheme.typography.headlineSmall,
                            color = when {
                                r.score < Readiness.LOW_BELOW -> GymTheme.extended.record
                                r.score < Readiness.MILD_BELOW -> GymTheme.extended.warning
                                else -> MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.semantics { contentDescription = "Recuperación ${r.score} sobre 100" },
                        )
                    }
                    WhyButton(r.ruleCodes, about = "Recuperación de hoy")
                }
                r.parts.forEach { p ->
                    Text("${p.nameEs}: ${p.detailEs}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    if (normal && r.volumeReduction > 0) "Hoy entrenas normal, como elegiste." else r.adviceEs,
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface,
                )
                if (r.volumeReduction > 0) {
                    TextButton(onClick = { container.training.setNormalDay(if (normal) null else today) }) {
                        Text(if (normal) "Usar el ajuste por recuperación" else "Entrenar normal hoy", color = GymTheme.extended.evidence)
                    }
                }
                DebugSeedButton(container, state)
            }
        }
    }
}

/** Solo en la versión de depuración: escribe una semana de datos de prueba en Health Connect. */
@Composable
private fun DebugSeedButton(container: DataContainer, state: ReadinessState) {
    if (!DebugHealth.available) return
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    TextButton(onClick = { scope.launch { DebugHealth.seed(context); state.refresh() } }) {
        Text("Depuración: datos de prueba (noche mala)", color = GymTheme.extended.warning)
    }
}

@Composable
private fun Box(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
            .padding(GymSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.sm),
    ) { content() }
}
