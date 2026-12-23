package com.gymapp.feature.library

import com.gymapp.core.designsystem.component.GymChipKind
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.gymapp.core.designsystem.component.GymChip
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme
import com.gymapp.core.engine.library.ExerciseFinder
import com.gymapp.core.engine.library.ExerciseQuery
import com.gymapp.core.model.BodyArea
import com.gymapp.core.model.Equipment
import com.gymapp.core.model.Exercise
import com.gymapp.core.model.Mechanic
import com.gymapp.core.model.MuscleGroup
import com.gymapp.feature.common.labelEs

/**
 * Biblioteca de ejercicios: búsqueda sin tildes, filtro por músculo y por el equipo del perfil.
 * Los ejercicios contraindicados por tus lesiones se ocultan (se pueden mostrar, marcados).
 * Con [onPick] funciona como selector (añadir o sustituir en una rutina).
 */
@Composable
fun ExerciseLibraryScreen(
    equipment: Set<Equipment>?,
    injuries: Set<BodyArea>,
    onBack: () -> Unit,
    title: String = "Ejercicios",
    onPick: ((Exercise) -> Unit)? = null,
) {
    BackHandler(onBack = onBack)
    var text by rememberSaveable { mutableStateOf("") }
    var muscle by rememberSaveable { mutableStateOf<MuscleGroup?>(null) }
    var onlyMine by rememberSaveable { mutableStateOf(equipment != null) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var detail by remember { mutableStateOf<Exercise?>(null) }
    val results = remember(text, muscle, onlyMine, showAll, equipment, injuries) {
        ExerciseFinder.search(ExerciseQuery(text, muscle, null, if (onlyMine) equipment else null, injuries, showAll))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(GymSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.sm),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(GymSpacing.md)) {
                TextButton(onClick = onBack) { Text("← Volver", color = GymTheme.extended.evidence) }
                Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                OutlinedTextField(
                    value = text, onValueChange = { text = it.take(40) }, singleLine = true,
                    label = { Text("Buscar por nombre, músculo o equipo") }, modifier = Modifier.fillMaxWidth(),
                )
                ChipRow {
                    GymChip("Todos", muscle == null, { muscle = null }, kind = GymChipKind.Radio, description = "Todos los músculos")
                    MuscleGroup.entries.forEach { m -> GymChip(m.nameEs, muscle == m, { muscle = if (muscle == m) null else m }, kind = GymChipKind.Radio) }
                }
                ChipRow {
                    if (equipment != null) GymChip("Solo mi equipo", onlyMine, { onlyMine = !onlyMine })
                    if (injuries.isNotEmpty()) GymChip("Mostrar desaconsejados", showAll, { showAll = !showAll })
                }
                Text("${results.size} ejercicios", style = MaterialTheme.typography.labelMedium, color = GymTheme.extended.textTertiary)
            }
        }
        items(results, key = { it.id }) { ex ->
            ExerciseRow(ex, ExerciseFinder.isContraindicated(ex, injuries)) { detail = ex }
        }
    }

    detail?.let { ex ->
        ExerciseDetailDialog(
            exercise = ex,
            contraindicated = ExerciseFinder.isContraindicated(ex, injuries),
            injuries = injuries,
            confirmLabel = if (onPick != null) "Elegir" else null,
            onConfirm = {
                detail = null
                onPick?.invoke(ex)
            },
            onDismiss = { detail = null },
        )
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(GymSpacing.sm)) { content() }
}

@Composable
fun ExerciseRow(exercise: Exercise, contraindicated: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(GymSpacing.md),
    ) {
        Column(Modifier.weight(1f)) {
            Text(exercise.nameEs, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                exercise.primaryMuscles.joinToString { it.nameEs } + " · " + equipmentText(exercise),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (contraindicated) Text("⚠", color = GymTheme.extended.warning)
    }
}

@Composable
fun ExerciseDetailDialog(
    exercise: Exercise,
    contraindicated: Boolean,
    injuries: Set<BodyArea>,
    confirmLabel: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(exercise.nameEs) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
                Line("Principales", exercise.primaryMuscles.joinToString { it.nameEs })
                if (exercise.secondaryMuscles.isNotEmpty()) Line("Secundarios", exercise.secondaryMuscles.joinToString { it.nameEs })
                Line("Equipo", equipmentText(exercise))
                Line("Tipo", (if (exercise.mechanic == Mechanic.COMPOUND) "Multiarticular" else "Aislamiento") + if (exercise.timed) " · por tiempo" else "")
                Line("Técnica", when (exercise.skill) { 1 -> "Sencilla"; 2 -> "Media"; else -> "Exigente" })
                if (contraindicated) {
                    Text(
                        "⚠ Desaconsejado con molestias en " + exercise.contraindications.filter { it in injuries }.joinToString { it.labelEs.lowercase() } +
                            ". Consulta a un profesional antes de incluirlo.",
                        style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.warning,
                    )
                }
            }
        },
        confirmButton = {
            if (confirmLabel != null) TextButton(onClick = onConfirm) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (confirmLabel != null) "Cancelar" else "Cerrar") } },
    )
}

@Composable
private fun Line(label: String, value: String) {
    Row {
        Text(label, style = MaterialTheme.typography.labelMedium, color = GymTheme.extended.textTertiary, modifier = Modifier.weight(0.4f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(0.6f))
    }
}

fun equipmentText(exercise: Exercise): String =
    exercise.equipment.joinToString { it.nameEs }.ifEmpty { Equipment.BODYWEIGHT.nameEs }
