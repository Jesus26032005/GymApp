package com.gymapp.feature.routine

import com.gymapp.core.designsystem.component.GymChipKind
import com.gymapp.feature.about.AboutScreen
import com.gymapp.feature.update.VersionRow
import com.gymapp.feature.common.SourcesScreen
import com.gymapp.feature.common.WhyButton
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.gymapp.core.data.DataContainer
import com.gymapp.core.data.db.RoutineEntity
import com.gymapp.core.engine.RoutineGenerator
import com.gymapp.core.engine.RoutineRequest
import com.gymapp.core.engine.SplitSelector
import com.gymapp.core.engine.library.RoutineTemplate
import com.gymapp.core.engine.library.RoutineTemplates
import com.gymapp.core.designsystem.component.EvidenceBadge
import com.gymapp.core.designsystem.component.GymButton
import com.gymapp.core.designsystem.component.GymButtonVariant
import com.gymapp.core.designsystem.component.GymChip
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme
import com.gymapp.core.evidence.EvidenceCatalog
import com.gymapp.feature.library.ExerciseLibraryScreen
import kotlinx.coroutines.launch

private enum class RoutinePage { HOME, GENERATOR, TEMPLATES, EDITOR, LIBRARY, SOURCES, ABOUT }

/**
 * Pestaña "Rutina": la rutina activa y las formas de tener otra (generarla, partir de una plantilla
 * o crearla a mano), el editor, la lista de rutinas guardadas y la biblioteca de ejercicios.
 */
@Composable
fun RoutineTab(
    container: DataContainer,
    request: RoutineRequest?,
    header: @Composable () -> Unit,
    onRedoScreening: () -> Unit,
) {
    var page by rememberSaveable { mutableStateOf(RoutinePage.HOME) }
    val home = { page = RoutinePage.HOME }
    when (page) {
        RoutinePage.HOME -> RoutineHome(container, header, onNavigate = { page = it })
        RoutinePage.GENERATOR -> {
            BackHandler(onBack = home)
            RoutineGeneratorScreen(
                initial = request,
                header = { TextButton(onClick = home) { Text("← Rutina", color = GymTheme.extended.evidence) } },
                onRedoScreening = onRedoScreening,
                onSaved = home,
            )
        }
        RoutinePage.TEMPLATES -> TemplatesScreen(container, request, onBack = home, onCreated = { page = RoutinePage.EDITOR })
        RoutinePage.EDITOR -> RoutineEditorScreen(container, request, onBack = home)
        RoutinePage.SOURCES -> SourcesScreen(onBack = home)
        RoutinePage.ABOUT -> AboutScreen(container, onBack = home, onOpenSources = { page = RoutinePage.SOURCES })
        RoutinePage.LIBRARY -> ExerciseLibraryScreen(
            equipment = request?.equipment,
            injuries = request?.injuries.orEmpty(),
            onBack = home,
        )
    }
}

@Composable
private fun RoutineHome(container: DataContainer, header: @Composable () -> Unit, onNavigate: (RoutinePage) -> Unit) {
    val scope = rememberCoroutineScope()
    val active by remember { container.routines.observeActive() }.collectAsState(initial = null)
    val routines by remember { container.routines.observeRoutines() }.collectAsState(initial = emptyList())
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<RoutineEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(GymSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.lg),
    ) {
        header()
        Text("Rutina", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)

        Card {
            val a = active
            if (a == null) {
                Text("Sin rutina activa", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            } else {
                Text(a.routine.name, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "${a.days.size} días · ${a.days.sumOf { it.exercises.size }} ejercicios · " + originLabel(a.routine.origin),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                a.days.forEach { d ->
                    Text(
                        "${d.day.name}: " + d.exercises.joinToString(", ") { it.exercise?.nameEs ?: "?" },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                GymButton("Editar", onClick = { onNavigate(RoutinePage.EDITOR) }, modifier = Modifier.fillMaxWidth())
            }
        }

        Text("NUEVA RUTINA", style = MaterialTheme.typography.labelSmall, color = GymTheme.extended.textTertiary)
        GymButton("Generar con mis respuestas", onClick = { onNavigate(RoutinePage.GENERATOR) }, variant = GymButtonVariant.Secondary, modifier = Modifier.fillMaxWidth())
        GymButton("Partir de una plantilla", onClick = { onNavigate(RoutinePage.TEMPLATES) }, variant = GymButtonVariant.Secondary, modifier = Modifier.fillMaxWidth())
        GymButton("Crear desde cero", onClick = { creating = true }, variant = GymButtonVariant.Secondary, modifier = Modifier.fillMaxWidth())
        GymButton("Biblioteca de ejercicios", onClick = { onNavigate(RoutinePage.LIBRARY) }, variant = GymButtonVariant.Dark, modifier = Modifier.fillMaxWidth())
        GymButton("¿En qué se basa GymApp?", onClick = { onNavigate(RoutinePage.SOURCES) }, variant = GymButtonVariant.Dark, modifier = Modifier.fillMaxWidth())

        val others = routines.filter { !it.active }
        if (others.isNotEmpty()) {
            Text("MIS RUTINAS", style = MaterialTheme.typography.labelSmall, color = GymTheme.extended.textTertiary)
            others.forEach { r ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium)
                        .padding(start = GymSpacing.md),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(r.name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        Text(originLabel(r.origin), style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.textTertiary)
                    }
                    TextButton(onClick = { scope.launch { container.routines.activate(r.id) } }) { Text("Usar", color = GymTheme.extended.evidence) }
                    TextButton(onClick = { deleting = r }) { Text("Borrar", color = GymTheme.extended.textTertiary) }
                }
            }
        }
        GymButton("Acerca de y privacidad", onClick = { onNavigate(RoutinePage.ABOUT) }, variant = GymButtonVariant.Dark, modifier = Modifier.fillMaxWidth())
        VersionRow()
    }

    if (creating) {
        var name by remember { mutableStateOf("Mi rutina") }
        var days by remember { mutableIntStateOf(3) }
        AlertDialog(
            onDismissRequest = { creating = false },
            title = { Text("Crear desde cero") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(GymSpacing.md)) {
                    OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, singleLine = true, label = { Text("Nombre") })
                    Text("Días", style = MaterialTheme.typography.labelMedium, color = GymTheme.extended.textTertiary)
                    Row(horizontalArrangement = Arrangement.spacedBy(GymSpacing.xs)) {
                        (1..SplitSelector.MAX_DAYS).forEach { d -> GymChip("$d", d == days, { days = d }, kind = GymChipKind.Radio, description = "$d días") }
                    }
                    if (days < 2) {
                        Text(
                            "La OMS recomienda fuerza al menos 2 días por semana.",
                            style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.warning,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    creating = false
                    scope.launch {
                        container.routines.createManual(name, (1..days).map { "Día $it" })
                        onNavigate(RoutinePage.EDITOR)
                    }
                }) { Text("Crear") }
            },
            dismissButton = { TextButton(onClick = { creating = false }) { Text("Cancelar") } },
        )
    }

    deleting?.let { r ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("¿Borrar «${r.name}»?") },
            text = { Text("Tus entrenos con esta rutina se conservan en el historial.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    scope.launch { container.routines.deleteRoutine(r.id) }
                }) { Text("Borrar") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun TemplatesScreen(container: DataContainer, request: RoutineRequest?, onBack: () -> Unit, onCreated: () -> Unit) {
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(GymSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.lg),
    ) {
        TextButton(onClick = onBack) { Text("← Rutina", color = GymTheme.extended.evidence) }
        Text("Plantillas", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Text(
            "Se adaptan a tus lesiones, tu edad y tu cuestionario de salud. Después puedes editarlas.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        RoutineTemplates.all.forEach { t ->
            Card {
                Text(t.nameEs, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(t.descriptionEs, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "${t.daysPerWeek} días · ${t.minutesPerSession} min · ${t.preset.labelEs}",
                    style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.textTertiary,
                )
                val rule = EvidenceCatalog.get(t.ruleCode)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
                    EvidenceBadge(rule.level)
                    Text(rule.statementEs, style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.evidence, modifier = Modifier.weight(1f))
                    WhyButton(listOf(rule.code), about = t.nameEs)
                }
                GymButton(
                    "Usar esta plantilla", enabled = !busy, variant = GymButtonVariant.Secondary, modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        busy = true
                        scope.launch {
                            useTemplate(container, t, request)
                            busy = false
                            onCreated()
                        }
                    },
                )
            }
        }
    }
}

private suspend fun useTemplate(container: DataContainer, t: RoutineTemplate, profile: RoutineRequest?) {
    val generated = RoutineGenerator.generate(t.toRequest(profile?.injuries.orEmpty(), profile?.age, profile?.parqPositive ?: false))
    container.routines.saveGenerated(generated, name = t.nameEs, origin = "template")
}

private fun originLabel(origin: String) = when (origin) {
    "generated" -> "generada"
    "template" -> "desde plantilla"
    else -> "creada a mano"
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
            .padding(GymSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.sm),
    ) { content() }
}
