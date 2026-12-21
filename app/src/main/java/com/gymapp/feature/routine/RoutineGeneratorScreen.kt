package com.gymapp.feature.routine

import androidx.compose.foundation.background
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import com.gymapp.core.data.DataContainerOwner
import com.gymapp.core.designsystem.component.GymButton
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import androidx.compose.ui.tooling.preview.Preview
import com.gymapp.core.designsystem.component.EvidenceBadge
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme
import com.gymapp.core.engine.GeneratedDay
import com.gymapp.core.engine.GeneratedRoutine
import com.gymapp.core.engine.PrescribedExercise
import com.gymapp.core.engine.RoutineGenerator
import com.gymapp.core.engine.RoutineNote
import com.gymapp.core.engine.RoutineRequest
import com.gymapp.core.evidence.EvidenceCatalog
import com.gymapp.core.model.MuscleGroup
import com.gymapp.feature.common.PreferencesForm
import com.gymapp.feature.common.WhyButton
import com.gymapp.feature.common.rememberPreferencesState

/**
 * La rutina generada a partir del perfil. Las respuestas se pueden ajustar aquí y la rutina se
 * recalcula al instante (el motor es local y determinista). Edad y PAR-Q+ vienen del onboarding.
 */
@Composable
fun RoutineGeneratorScreen(
    initial: RoutineRequest?,
    header: @Composable () -> Unit = {},
    onRedoScreening: () -> Unit = {},
    onSaved: () -> Unit = {},
) {
    val prefs = rememberPreferencesState(initial)
    val age = initial?.age
    val parqPositive = initial?.parqPositive ?: false
    val request = prefs.toRequest(age, parqPositive)
    val routine = remember(request) { RoutineGenerator.generate(request) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(GymSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.lg),
    ) {
        header()
        Text("Tu rutina", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Text(
            "Ajusta tus respuestas y la rutina cambia al momento. Cada decisión cita su fuente.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        PreferencesForm(prefs)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (parqPositive) "PAR-Q+: intensidad baja hasta tener el visto bueno de un profesional." else "PAR-Q+: sin respuestas positivas.",
                style = MaterialTheme.typography.bodySmall,
                color = if (parqPositive) GymTheme.extended.warning else GymTheme.extended.textTertiary,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRedoScreening) { Text("Repetir", color = GymTheme.extended.evidence) }
        }

        RoutineSummary(routine)
        SaveSection(routine, onSaved)
        routine.warnings.forEach { Warning(it) }
        routine.days.forEach { DayCard(it) }
        VolumeCard(routine)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("¿Por qué esta rutina?", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
            WhyButton(routine.ruleCodes, about = "Todas las reglas usadas para generar esta rutina")
        }
        routine.notes.forEach { NoteRow(it) }
        Text(
            "Esta app no sustituye el consejo médico.",
            style = MaterialTheme.typography.bodySmall,
            color = GymTheme.extended.textTertiary,
        )
    }
}

/** Guarda la rutina como activa (Room + outbox) y muestra el estado de sincronización. */
@Composable
private fun SaveSection(routine: GeneratedRoutine, onSaved: () -> Unit) {
    val preview = LocalInspectionMode.current
    val container = if (preview) null else (LocalContext.current.applicationContext as DataContainerOwner).dataContainer
    val scope = rememberCoroutineScope()
    val active by remember(container) { container?.routines?.observeActive() ?: flowOf(null) }.collectAsState(initial = null)
    val pending by remember(container) { container?.pendingChanges ?: flowOf(0) }.collectAsState(initial = 0)
    var saving by remember { mutableStateOf(false) }

    GymButton(
        text = if (saving) "Guardando…" else "Guardar como mi rutina",
        enabled = !saving && container != null,
        onClick = {
            val c = container ?: return@GymButton
            saving = true
            scope.launch {
                try {
                    c.profile.savePreferences(routine.request)
                    c.routines.saveGenerated(routine)
                    onSaved()
                } finally {
                    saving = false
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
    active?.let { saved ->
        val syncText = when {
            container?.syncEngine == null -> "solo en este móvil (Supabase sin configurar)"
            pending > 0 -> "$pending cambios pendientes de sincronizar"
            else -> "sincronizada"
        }
        Text(
            "Rutina activa: ${saved.routine.name} · ${saved.days.size} días · $syncText",
            style = MaterialTheme.typography.bodySmall,
            color = GymTheme.extended.textTertiary,
        )
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
            .padding(GymSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.sm),
    ) { content() }
}

@Composable
private fun RoutineSummary(routine: GeneratedRoutine) = Card {
    Text(routine.split.name, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
    Text(
        "${routine.days.size} días · objetivo ${routine.targetSets} series semanales por músculo " +
            "(rango ${routine.volumeTarget.weeklySets.first}–${routine.volumeTarget.weeklySets.last})",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Warning(text: String) {
    Text(
        "⚠ $text",
        modifier = Modifier
            .fillMaxWidth()
            .background(GymTheme.extended.surface2, MaterialTheme.shapes.medium)
            .padding(GymSpacing.md),
        style = MaterialTheme.typography.bodyMedium,
        color = GymTheme.extended.warning,
    )
}

@Composable
private fun DayCard(day: GeneratedDay) = Card {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(day.template.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Text("~${day.estimatedMinutes} min", style = MaterialTheme.typography.labelMedium, color = GymTheme.extended.textTertiary)
    }
    day.exercises.forEach { ExerciseRow(it) }
}

@Composable
private fun ExerciseRow(item: PrescribedExercise) {
    val p = item.prescription
    val unit = if (item.exercise.timed) "s" else "reps"
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(item.exercise.nameEs, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            WhyButton(p.ruleCodes, about = "Series, repeticiones, RIR y descanso de ${item.exercise.nameEs}")
        }
        Text(
            "${item.sets} × ${p.reps.first}–${p.reps.last} $unit · RIR ${p.rir.first}–${p.rir.last} · descanso ${p.restSeconds} s",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun VolumeCard(routine: GeneratedRoutine) = Card {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Volumen semanal", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        WhyButton(
            listOf(EvidenceCatalog.FREQ_2X, EvidenceCatalog.VOL_FRACTIONAL) +
                routine.ruleCodes.filter { it == EvidenceCatalog.VOL_START_10 || it == EvidenceCatalog.VOL_ADV_12_20 },
            about = "Series semanales por músculo y frecuencia",
        )
    }
    MuscleGroup.entries.filter { it.major }.forEach { m ->
        val sets = routine.weeklySets.getValue(m)
        val ok = sets >= routine.minimumSets && routine.frequency.getValue(m) >= 2
        Row {
            Text(m.nameEs, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            Text(
                "${formatSets(sets)} series · ${routine.frequency.getValue(m)}×/sem",
                style = MaterialTheme.typography.bodyMedium,
                color = if (ok) GymTheme.extended.evidence else GymTheme.extended.warning,
            )
        }
    }
    Text(
        "Las series indirectas cuentan como media serie.",
        style = MaterialTheme.typography.bodySmall,
        color = GymTheme.extended.textTertiary,
    )
}

private fun formatSets(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else value.toString().replace('.', ',')

@Composable
private fun NoteRow(note: RoutineNote) {
    val rule = note.ruleCode?.let { EvidenceCatalog.rulesFor(listOf(it)).firstOrNull() }
    Card {
        Text(note.textEs, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        if (rule != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
                EvidenceBadge(rule.level)
                Text(rule.citation, style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.textTertiary, modifier = Modifier.weight(1f))
                WhyButton(listOf(rule.code))
            }
        }
    }
}

@Preview(widthDp = 360, heightDp = 1600)
@Composable
private fun RoutineGeneratorPreview() = GymTheme { RoutineGeneratorScreen(initial = null) }
