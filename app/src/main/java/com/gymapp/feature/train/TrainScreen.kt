package com.gymapp.feature.train

import com.gymapp.feature.health.rememberReadiness
import com.gymapp.feature.health.ReadinessCard
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gymapp.core.data.DataContainer
import com.gymapp.core.data.db.WorkoutEntity
import com.gymapp.core.data.repository.SavedRoutine
import com.gymapp.core.designsystem.component.GymButton
import com.gymapp.core.designsystem.component.GymButtonVariant
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Pestaña "Entrenar": entreno en curso, días de la rutina activa (con el que toca hoy) e historial. */
@Composable
fun TrainScreen(container: DataContainer, header: @Composable () -> Unit, onOpenSession: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val routine by remember { container.routines.observeActive() }.collectAsState(initial = null)
    val open by remember { container.workouts.observeOpen() }.collectAsState(initial = null)
    val history by remember { container.workouts.observeHistory() }.collectAsState(initial = emptyList())
    var starting by remember { mutableStateOf(false) }
    val readiness = rememberReadiness(container)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(GymSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.lg),
    ) {
        header()
        Text("Entrenar", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)

        if (open == null) ReadinessCard(container, readiness)

        open?.let { w ->
            Card {
                Text("Entreno en curso", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text("Empezado a las ${time(w.startedAt)}", style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.textTertiary)
                GymButton("Continuar", onClick = { onOpenSession(w.id) }, modifier = Modifier.fillMaxWidth())
            }
        }

        val r = routine
        if (r == null) {
            Text(
                "Aún no tienes una rutina activa. Créala en la pestaña «Rutina».",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val next = nextDayId(r, history)
            Text(r.routine.name.uppercase(), style = MaterialTheme.typography.labelSmall, color = GymTheme.extended.textTertiary)
            r.days.forEach { d ->
                val isNext = d.day.id == next
                Card(highlight = isNext) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(d.day.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        if (isNext) Text("TOCA HOY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(
                        d.exercises.joinToString(" · ") { it.exercise?.nameEs ?: "Ejercicio" },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    GymButton(
                        text = if (open != null) "Termina antes el entreno en curso" else "Empezar",
                        enabled = open == null && !starting,
                        variant = if (isNext) GymButtonVariant.Primary else GymButtonVariant.Secondary,
                        onClick = {
                            starting = true
                            scope.launch {
                                val id = container.workouts.start(d.day.id, readiness.result?.score)
                                starting = false
                                onOpenSession(id)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        val done = history.filter { it.endedAt != null }.take(10)
        if (done.isNotEmpty()) {
            Text("HISTORIAL", style = MaterialTheme.typography.labelSmall, color = GymTheme.extended.textTertiary)
            done.forEach { w ->
                Row {
                    Text(date(w.startedAt), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    Text("${minutes(w)} min", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** El día siguiente (en orden) al último entrenado de esta rutina; el primero si no hay ninguno. */
internal fun nextDayId(routine: SavedRoutine, history: List<WorkoutEntity>): String? {
    val ids = routine.days.map { it.day.id }
    if (ids.isEmpty()) return null
    val last = history.filter { it.endedAt != null }.firstOrNull { it.routineDayId in ids } ?: return ids.first()
    return ids[(ids.indexOf(last.routineDayId) + 1) % ids.size]
}

@Composable
private fun Card(highlight: Boolean = false, content: @Composable () -> Unit) {
    var modifier = Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
    if (highlight) modifier = modifier.border(1.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.large)
    Column(modifier.padding(GymSpacing.lg), verticalArrangement = Arrangement.spacedBy(GymSpacing.sm)) { content() }
}

private val zone: ZoneId get() = ZoneId.systemDefault()
private val es = Locale.forLanguageTag("es")
private fun time(ms: Long) = DateTimeFormatter.ofPattern("HH:mm", es).format(Instant.ofEpochMilli(ms).atZone(zone))
private fun date(ms: Long) = DateTimeFormatter.ofPattern("EEE d MMM", es).format(Instant.ofEpochMilli(ms).atZone(zone))
private fun minutes(w: WorkoutEntity) = (((w.endedAt ?: w.startedAt) - w.startedAt) / 60_000).toInt()
