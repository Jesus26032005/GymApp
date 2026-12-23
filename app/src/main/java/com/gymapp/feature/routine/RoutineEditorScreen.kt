package com.gymapp.feature.routine

import com.gymapp.core.designsystem.component.GymStepButton
import com.gymapp.core.designsystem.component.GymChipKind
import com.gymapp.feature.common.WhyButton
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gymapp.core.data.DataContainer
import com.gymapp.core.data.db.RoutineExerciseEntity
import com.gymapp.core.data.repository.SavedRoutineExercise
import com.gymapp.core.designsystem.component.GymButton
import com.gymapp.core.designsystem.component.GymButtonVariant
import com.gymapp.core.designsystem.component.GymChip
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme
import com.gymapp.core.engine.Prescriptions
import com.gymapp.core.engine.RoutineRequest
import com.gymapp.core.engine.library.ExerciseFinder
import com.gymapp.core.model.Experience
import com.gymapp.core.model.Goal
import com.gymapp.feature.library.ExerciseLibraryScreen
import com.gymapp.feature.library.ExerciseRow
import kotlinx.coroutines.launch

/** A qué se aplica el ejercicio elegido en la biblioteca. */
private sealed interface Pick {
    data class AddTo(val dayId: String) : Pick
    data class Replace(val rowId: String) : Pick
}

/**
 * Editor de la rutina activa: días, ejercicios y su prescripción. Los ejercicios nuevos llegan con la
 * prescripción del motor para tu objetivo y experiencia; los cambios se guardan al momento y se sincronizan.
 */
@Composable
fun RoutineEditorScreen(container: DataContainer, request: RoutineRequest?, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()
    val saved by remember { container.routines.observeActive() }.collectAsState(initial = null)
    var pick by remember { mutableStateOf<Pick?>(null) }
    var editing by remember { mutableStateOf<SavedRoutineExercise?>(null) }
    var swapping by remember { mutableStateOf<SavedRoutineExercise?>(null) }
    var renaming by remember { mutableStateOf<Pair<String, String>?>(null) } // (id de día o "routine", nombre)
    var removingDay by remember { mutableStateOf<String?>(null) }
    val equipment = request?.equipment
    val injuries = request?.injuries.orEmpty()

    pick?.let { p ->
        ExerciseLibraryScreen(
            equipment = equipment, injuries = injuries, onBack = { pick = null },
            title = if (p is Pick.AddTo) "Añadir ejercicio" else "Sustituir ejercicio",
            onPick = { ex ->
                pick = null
                scope.launch {
                    when (p) {
                        is Pick.AddTo -> {
                            val rx = Prescriptions.forExercise(
                                request?.goal ?: Goal.HYPERTROPHY, ex.mechanic,
                                request?.experience ?: Experience.BEGINNER, request?.parqPositive ?: false,
                            )
                            container.routines.addExercise(p.dayId, ex, 3, rx.reps, rx.rir.last.coerceIn(0, 5), rx.restSeconds, rx.ruleCodes)
                        }
                        is Pick.Replace -> container.routines.replaceExercise(p.rowId, ex)
                    }
                }
            },
        )
        return
    }

    val routine = saved
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(GymSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.lg),
    ) {
        TextButton(onClick = onBack) { Text("← Listo", color = GymTheme.extended.evidence) }
        if (routine == null) {
            Text("No hay una rutina activa.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(routine.routine.name, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
            TextButton(onClick = { renaming = "routine" to routine.routine.name }) { Text("Renombrar", color = GymTheme.extended.evidence) }
        }
        Text(
            "Los cambios se guardan al momento. Los ejercicios nuevos llevan la prescripción recomendada para tu objetivo.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        routine.days.forEach { d ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
                    .padding(GymSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(GymSpacing.sm),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(d.day.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    TextButton(onClick = { renaming = d.day.id to d.day.name }) { Text("Renombrar", color = GymTheme.extended.textTertiary) }
                    TextButton(onClick = { removingDay = d.day.id }) { Text("Quitar", color = GymTheme.extended.textTertiary) }
                }
                d.exercises.forEachIndexed { i, item ->
                    val r = item.row
                    Column(verticalArrangement = Arrangement.spacedBy(GymSpacing.xs)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(item.exercise?.nameEs ?: "Ejercicio desconocido", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            WhyButton(r.ruleCodes, about = "Prescripción recomendada al crear este ejercicio")
                        }
                        Text(
                            "${r.sets} × ${r.repMin}–${r.repMax}" + (r.targetRir?.let { " · RIR $it" } ?: "") + " · ${r.restSeconds ?: 90} s",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(GymSpacing.xs)) {
                            GymChip("Editar", false, { editing = item }, kind = GymChipKind.Action)
                            if (item.exercise != null) GymChip("Cambiar", false, { swapping = item }, kind = GymChipKind.Action)
                            if (i > 0) GymChip("↑", false, { scope.launch { container.routines.moveExercise(r.id, -1) } }, kind = GymChipKind.Action, description = "Subir ${item.exercise?.nameEs ?: "ejercicio"}")
                            if (i < d.exercises.lastIndex) GymChip("↓", false, { scope.launch { container.routines.moveExercise(r.id, +1) } }, kind = GymChipKind.Action, description = "Bajar ${item.exercise?.nameEs ?: "ejercicio"}")
                            GymChip("✕", false, { scope.launch { container.routines.removeExercise(r.id) } }, kind = GymChipKind.Action, description = "Quitar ${item.exercise?.nameEs ?: "ejercicio"}")
                        }
                    }
                }
                GymButton("+ Añadir ejercicio", onClick = { pick = Pick.AddTo(d.day.id) }, variant = GymButtonVariant.Secondary, modifier = Modifier.fillMaxWidth())
            }
        }
        GymButton(
            "+ Añadir día",
            onClick = { scope.launch { container.routines.addDay(routine.routine.id, "Día ${routine.days.size + 1}") } },
            variant = GymButtonVariant.Dark,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    editing?.let { item ->
        PrescriptionDialog(
            item = item,
            onSave = { row ->
                editing = null
                scope.launch { container.routines.updateExercise(row) }
            },
            onDismiss = { editing = null },
        )
    }

    swapping?.let { item ->
        val alternatives = remember(item) { ExerciseFinder.alternatives(item.exercise!!, equipment, injuries) }
        AlertDialog(
            onDismissRequest = { swapping = null },
            title = { Text("Cambiar ${item.exercise!!.nameEs}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
                    Text("Alternativas con el mismo movimiento y tu equipo:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (alternatives.isEmpty()) Text("No hay alternativas con tu equipo.", style = MaterialTheme.typography.bodySmall)
                    alternatives.forEach { ex ->
                        ExerciseRow(ex, contraindicated = false) {
                            swapping = null
                            scope.launch { container.routines.replaceExercise(item.row.id, ex) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    swapping = null
                    pick = Pick.Replace(item.row.id)
                }) { Text("Buscar en la biblioteca") }
            },
            dismissButton = { TextButton(onClick = { swapping = null }) { Text("Cancelar") } },
        )
    }

    renaming?.let { (id, current) ->
        var name by remember(id) { mutableStateOf(current) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(if (id == "routine") "Nombre de la rutina" else "Nombre del día") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    renaming = null
                    scope.launch {
                        if (id == "routine") routine?.let { container.routines.renameRoutine(it.routine.id, name) } else container.routines.renameDay(id, name)
                    }
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancelar") } },
        )
    }

    removingDay?.let { dayId ->
        AlertDialog(
            onDismissRequest = { removingDay = null },
            title = { Text("¿Quitar este día?") },
            text = { Text("Se quitan también sus ejercicios. Tus entrenos anteriores no se borran.") },
            confirmButton = {
                TextButton(onClick = {
                    removingDay = null
                    scope.launch { container.routines.removeDay(dayId) }
                }) { Text("Quitar") }
            },
            dismissButton = { TextButton(onClick = { removingDay = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun PrescriptionDialog(item: SavedRoutineExercise, onSave: (RoutineExerciseEntity) -> Unit, onDismiss: () -> Unit) {
    val r = item.row
    var sets by remember { mutableIntStateOf(r.sets) }
    var repMin by remember { mutableIntStateOf(r.repMin) }
    var repMax by remember { mutableIntStateOf(r.repMax) }
    var rir by remember { mutableStateOf(r.targetRir) }
    var rest by remember { mutableIntStateOf(r.restSeconds ?: 90) }
    val timed = item.exercise?.timed == true
    val repStep = if (timed) 5 else 1
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.exercise?.nameEs ?: "Ejercicio") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(GymSpacing.md)) {
                Stepper("Series", "$sets", { sets = (sets - 1).coerceAtLeast(1) }, { sets = (sets + 1).coerceAtMost(10) })
                Stepper(if (timed) "Mín. (s)" else "Reps mín.", "$repMin", { repMin = (repMin - repStep).coerceAtLeast(1) }, {
                    repMin += repStep
                    if (repMax < repMin) repMax = repMin
                })
                Stepper(if (timed) "Máx. (s)" else "Reps máx.", "$repMax", { repMax = (repMax - repStep).coerceAtLeast(repMin) }, { repMax += repStep })
                Stepper("Descanso", "$rest s", { rest = (rest - 15).coerceAtLeast(30) }, { rest = (rest + 15).coerceAtMost(600) })
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GymSpacing.xs)) {
                    Text("RIR", style = MaterialTheme.typography.labelMedium, color = GymTheme.extended.textTertiary, modifier = Modifier.width(72.dp))
                    (0..4).forEach { v -> GymChip("$v", rir == v, { rir = v }, kind = GymChipKind.Radio, description = "RIR $v") }
                }
                if (rest < Prescriptions.MIN_REST_SECONDS) {
                    Text("Con menos de 60 s de descanso se pierde algo de hipertrofia.", style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.warning)
                }
                if ((rir ?: 2) == 0) {
                    Text("No hace falta llegar al fallo: 1–3 repeticiones en reserva dan resultados similares.", style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.warning)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(r.copy(sets = sets, repMin = repMin, repMax = repMax, targetRir = rir, restSeconds = rest)) }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun Stepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = GymTheme.extended.textTertiary, modifier = Modifier.width(72.dp))
        GymStepButton("−", "Bajar ${label.lowercase()}", onMinus)
        Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.width(64.dp), textAlign = TextAlign.Center)
        GymStepButton("+", "Subir ${label.lowercase()}", onPlus)
    }
}

