package com.gymapp.feature.session

import com.gymapp.core.engine.readiness.Readiness
import com.gymapp.core.engine.session.PlateauDetector
import com.gymapp.core.engine.session.Deload
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.selection.selectableGroup
import com.gymapp.core.designsystem.component.GymChipKind
import com.gymapp.core.designsystem.component.GymStepButton
import com.gymapp.feature.common.WhyButton
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.gymapp.core.data.DataContainer
import com.gymapp.core.data.db.RoutineExerciseEntity
import com.gymapp.core.data.db.WorkoutSetEntity
import com.gymapp.core.data.repository.SavedRoutineExercise
import com.gymapp.core.designsystem.component.EvidenceBadge
import com.gymapp.core.designsystem.component.GymButton
import com.gymapp.core.designsystem.component.GymButtonVariant
import com.gymapp.core.designsystem.component.GymChip
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme
import com.gymapp.core.engine.session.ExerciseSuggestion
import com.gymapp.core.engine.session.PlannedSets
import com.gymapp.core.engine.session.PreviousSet
import com.gymapp.core.engine.session.SessionCoach
import com.gymapp.core.engine.stats.PersonalRecord
import com.gymapp.core.engine.stats.TrainingStats
import com.gymapp.core.evidence.EvidenceCatalog
import com.gymapp.core.model.Equipment
import com.gymapp.feature.common.WeightUnit
import com.gymapp.feature.common.formatNumber
import com.gymapp.feature.progress.headline
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/** [plan]: lo que toca hoy (en una descarga, menos series y más RIR que en la rutina). */
private data class Coaching(val suggestion: ExerciseSuggestion, val previous: List<PreviousSet>, val plan: PlannedSets, val deload: Boolean)

private data class Summary(val minutes: Int, val sets: Int, val volumeKg: Double, val records: List<PersonalRecord> = emptyList())

private fun RoutineExerciseEntity.toPlan() = PlannedSets(sets, repMin, repMax, targetRir, restSeconds ?: 90)

/**
 * Sesión en vivo (PLAN.md Fase 1, puntos 3 y 4): cada serie viene rellenada con la última sesión
 * y se registra con un toque; al registrarla empieza el descanso, que avisa con vibración y notificación.
 */
@Composable
fun LiveSessionScreen(container: DataContainer, workoutId: String, unit: WeightUnit, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val workout by remember(workoutId) { container.workouts.observeWorkout(workoutId) }.collectAsState(initial = null)
    val sets by remember(workoutId) { container.workouts.observeSets(workoutId) }.collectAsState(initial = emptyList())
    val dayId = workout?.routineDayId
    val day by remember(dayId) { dayId?.let { container.routines.observeDay(it) } ?: flowOf(null) }.collectAsState(initial = null)
    var coaching by remember { mutableStateOf<Map<String, Coaching>>(emptyMap()) }

    var restEndsAt by rememberSaveable { mutableStateOf<Long?>(null) }
    var restLabel by rememberSaveable { mutableStateOf("") }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var confirmFinish by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf<Summary?>(null) }

    val deloadUntil by container.training.deloadUntil.collectAsState()
    val deload = (deloadUntil ?: 0L) > now
    // Recuperación baja según Health Connect: menos series hoy, salvo que la persona eligiera entrenar normal.
    // En una descarga no se quita más.
    val normalDay by container.training.normalDay.collectAsState()
    val readiness = workout?.readinessScore
    val readinessCut = if (readiness == null || deload || normalDay == workout?.let { day(it.startedAt) }) 0.0 else Readiness.reductionFor(readiness)

    // Autocompletado: se calcula una vez por día de rutina (la sesión anterior no cambia durante esta).
    // En descarga: menos series y carga; si un ejercicio lleva 3 sesiones sin mejorar, se avisa.
    LaunchedEffect(day?.exercises?.map { it.row.id }, deload, readinessCut) {
        val d = day ?: return@LaunchedEffect
        val history = container.workouts.loggedSets()
        coaching = d.exercises.mapNotNull { item ->
            val exercise = item.exercise ?: return@mapNotNull null
            val previous = container.workouts.lastSessionSets(item.row.exerciseId, workoutId)
                .map { PreviousSet(it.weightKg, it.reps, it.rir) }
            val plan = item.row.toPlan()
            val coached = if (deload) {
                Coaching(Deload.suggestion(exercise, plan, previous), previous, Deload.plan(plan), deload = true)
            } else {
                val today = plan.copy(sets = Readiness.sets(plan.sets, readinessCut))
                val s = SessionCoach.suggest(exercise, today, previous).let { it.copy(sets = it.sets.take(today.sets)) }
                val plateau = PlateauDetector.hint(PlateauDetector.trend(exercise, history, System.currentTimeMillis()))
                Coaching(if (s.hint == null && plateau != null) s.copy(hint = plateau) else s, previous, today, deload = false)
            }
            item.row.id to coached
        }.toMap()
    }

    // Permiso de notificaciones (Android 13+) para el aviso de fin de descanso
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    LaunchedEffect(restEndsAt) {
        val end = restEndsAt ?: return@LaunchedEffect
        while (true) {
            now = System.currentTimeMillis()
            if (now >= end) {
                RestAlarm.cancel(context)
                RestAlarm.vibrate(context)
                restEndsAt = null
                break
            }
            delay(200)
        }
    }

    fun startRest(seconds: Int, label: String) {
        val end = System.currentTimeMillis() + seconds * 1_000L
        restEndsAt = end
        restLabel = label
        RestAlarm.schedule(context, end, label)
    }

    BackHandler { onClose() } // volver no termina el entreno: queda "en curso"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(GymSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(day?.day?.name ?: "Entreno libre", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                workout?.let {
                    Text(clock((now - it.startedAt) / 1_000), style = MaterialTheme.typography.labelMedium, color = GymTheme.extended.textTertiary)
                }
            }
            TextButton(onClick = onClose) { Text("Minimizar", color = GymTheme.extended.evidence) }
        }

        if (deload) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GymTheme.extended.evidence.copy(alpha = 0.12f), MaterialTheme.shapes.medium)
                    .padding(horizontal = GymSpacing.md, vertical = GymSpacing.sm),
            ) {
                Text(
                    "Semana de descarga: menos series y menos carga para recuperarte.",
                    style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.evidence, modifier = Modifier.weight(1f),
                )
                WhyButton(listOf(EvidenceCatalog.DELOAD_4_8), about = "Semana de descarga")
            }
        }

        if (readinessCut > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GymTheme.extended.warning.copy(alpha = 0.12f), MaterialTheme.shapes.medium)
                    .padding(horizontal = GymSpacing.md, vertical = GymSpacing.sm),
            ) {
                Text(
                    "Recuperación $readiness/100: hoy un ${(readinessCut * 100).toInt()}\u00a0% menos de series, con la misma carga.",
                    style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.warning, modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { workout?.let { container.training.setNormalDay(day(it.startedAt)) } }) {
                    Text("Entrenar normal", color = GymTheme.extended.evidence)
                }
            }
        }

        restEndsAt?.let { end ->
            RestBanner(
                remainingSeconds = ((end - now + 999) / 1_000).coerceAtLeast(0),
                label = restLabel,
                onAdd = { startRest((((end - System.currentTimeMillis()) / 1_000) + 15).toInt(), restLabel) },
                onSkip = {
                    RestAlarm.cancel(context)
                    restEndsAt = null
                },
            )
        }

        day?.exercises?.forEach { item ->
            val done = sets.filter { it.exerciseId == item.row.exerciseId }
            ExerciseCard(
                item = item,
                done = done,
                coaching = coaching[item.row.id],
                unit = unit,
                onLog = { weightKg, reps, rir ->
                    scope.launch { container.workouts.logSet(workoutId, item.row.exerciseId, weightKg, reps, rir) }
                    val planned = coaching[item.row.id]?.plan?.sets ?: item.row.sets
                    val next = if (done.size + 1 < planned) "${item.exercise?.nameEs ?: "Serie"}: serie ${done.size + 2}" else "Siguiente ejercicio"
                    startRest(item.row.restSeconds ?: 90, next)
                },
                onUndo = { id -> scope.launch { container.workouts.deleteSet(id) } },
            )
        }

        GymButton("Terminar entreno", onClick = { confirmFinish = true }, variant = GymButtonVariant.Secondary, modifier = Modifier.fillMaxWidth())
    }

    if (confirmFinish) {
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text(if (sets.isEmpty()) "¿Descartar el entreno?" else "¿Terminar el entreno?") },
            text = { Text(if (sets.isEmpty()) "No has registrado ninguna serie." else "Llevas ${sets.size} series.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmFinish = false
                    RestAlarm.cancel(context)
                    restEndsAt = null
                    val start = workout?.startedAt ?: System.currentTimeMillis()
                    val result = Summary(
                        minutes = ((System.currentTimeMillis() - start) / 60_000).toInt(),
                        sets = sets.size,
                        volumeKg = sets.sumOf { (it.weightKg ?: 0.0) * (it.reps ?: 0) },
                    )
                    scope.launch {
                        if (sets.isEmpty()) {
                            container.workouts.discard(workoutId)
                            onClose()
                        } else {
                            container.workouts.finish(workoutId)
                            summary = result.copy(records = TrainingStats.newRecords(container.workouts.loggedSets(), workoutId))
                        }
                    }
                }) { Text(if (sets.isEmpty()) "Descartar" else "Terminar") }
            },
            dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text("Seguir") } },
        )
    }

    summary?.let { s ->
        AlertDialog(
            onDismissRequest = { onClose() },
            title = { Text("¡Buen trabajo!") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
                    Text("${s.minutes} min · ${s.sets} series · ${formatNumber(unit.fromKg(s.volumeKg))} ${unit.label} de volumen total")
                    s.records.forEach { r ->
                        Text("🏆 ${r.exercise.nameEs}: ${headline(r, unit)}", color = GymTheme.extended.record)
                    }
                }
            },
            confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } },
        )
    }
}

@Composable
private fun RestBanner(remainingSeconds: Long, label: String, onAdd: () -> Unit, onSkip: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(GymTheme.extended.surface2, MaterialTheme.shapes.large)
            .padding(GymSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(GymSpacing.sm),
    ) {
        Text("DESCANSO", style = MaterialTheme.typography.labelSmall, color = GymTheme.extended.textTertiary)
        Text(clock(remainingSeconds), fontSize = 48.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
            WhyButton(listOf(EvidenceCatalog.REST_60_90), about = "Duración del descanso entre series")
            GymChip("+15 s", false, onAdd, kind = GymChipKind.Action, description = "Añadir 15 segundos de descanso")
            GymChip("Saltar", false, onSkip, kind = GymChipKind.Action, description = "Saltar el descanso")
        }
        val context = LocalContext.current
        // Se vuelve a comprobar al volver de Ajustes (la pantalla se recompone con cada segundo del contador)
        if (!RestAlarm.exactAllowed(context)) {
            TextButton(onClick = { RestAlarm.requestExact(context) }) {
                Text(
                    "Con la app cerrada el aviso puede llegar tarde. Permitir avisos puntuales",
                    style = MaterialTheme.typography.labelMedium,
                    color = GymTheme.extended.textTertiary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun ExerciseCard(
    item: SavedRoutineExercise,
    done: List<WorkoutSetEntity>,
    coaching: Coaching?,
    unit: WeightUnit,
    onLog: (weightKg: Double?, reps: Int, rir: Int?) -> Unit,
    onUndo: (String) -> Unit,
) {
    val row = item.row
    // Lo que toca hoy: la rutina o, en una descarga, su versión reducida
    val plan = coaching?.plan ?: row.toPlan()
    val exercise = item.exercise
    val timed = exercise?.timed == true
    val bodyweight = exercise?.equipment == setOf(Equipment.BODYWEIGHT)
    val repUnit = if (timed) "s" else "reps"
    val index = done.size
    val target = coaching?.suggestion?.sets?.let { it.getOrNull(index) ?: it.lastOrNull() }

    // La serie siguiente hereda el peso de la anterior de hoy; las repeticiones, de la sugerencia.
    // Se recalcula cuando llega la sugerencia (se carga de Room tras la primera composición).
    var weightKg by remember(row.id, index, coaching) { mutableStateOf(done.lastOrNull()?.weightKg ?: target?.weightKg) }
    var reps by remember(row.id, index, coaching) { mutableIntStateOf(done.lastOrNull()?.reps ?: target?.reps ?: plan.repMin) }
    var rir by remember(row.id, index, coaching) { mutableStateOf(plan.targetRir) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
            .padding(GymSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(exercise?.nameEs ?: "Ejercicio", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            WhyButton(row.ruleCodes + listOfNotNull(coaching?.suggestion?.hint?.ruleCode), about = "Series, repeticiones, RIR y descanso de ${exercise?.nameEs ?: "este ejercicio"}")
        }
        Text(
            "${plan.sets} × ${plan.repMin}–${plan.repMax} $repUnit" + (plan.targetRir?.let { " · RIR $it" } ?: "") + " · descanso ${plan.restSeconds} s" + if (coaching?.deload == true) " · descarga" else "",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        coaching?.previous?.takeIf { it.isNotEmpty() }?.let { prev ->
            Text(
                "Anterior: " + prev.joinToString(", ") { p -> (p.weightKg?.let { unit.format(it) + " × " } ?: "") + (p.reps ?: "–") },
                style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.textTertiary,
            )
        }
        if (index == 0) {
            coaching?.suggestion?.hint?.let { hint ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
                    EvidenceBadge(EvidenceCatalog.get(hint.ruleCode).level)
                    Text(hint.textEs, style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.evidence)
                }
            }
        }

        done.forEachIndexed { i, s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "✓ ${i + 1}   " + (s.weightKg?.let { unit.format(it) + " × " } ?: "") + "${s.reps ?: "–"} $repUnit" + (s.rir?.let { " · RIR $it" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f),
                )
                if (i == done.lastIndex) TextButton(onClick = { onUndo(s.id) }) { Text("Deshacer", color = GymTheme.extended.textTertiary) }
            }
        }

        if (!bodyweight || weightKg != null) {
            Stepper(
                label = unit.label,
                spokenName = "peso",
                value = weightKg?.let { formatNumber(unit.fromKg(it)) } ?: "—",
                onMinus = { weightKg = weightKg?.let { unit.toKg((unit.fromKg(it) - unit.step).coerceAtLeast(0.0)) } },
                onPlus = { weightKg = unit.toKg((weightKg?.let(unit::fromKg) ?: 0.0) + unit.step) },
            )
        }
        Stepper(
            label = repUnit,
            spokenName = if (timed) "segundos" else "repeticiones",
            value = reps.toString(),
            onMinus = { reps = (reps - if (timed) 5 else 1).coerceAtLeast(0) },
            onPlus = { reps += if (timed) 5 else 1 },
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GymSpacing.xs),
            modifier = Modifier.selectableGroup().semantics { contentDescription = "Repeticiones en reserva (RIR)" },
        ) {
            Text("RIR", style = MaterialTheme.typography.labelMedium, color = GymTheme.extended.textTertiary, modifier = Modifier.width(36.dp))
            (0..4).forEach { v -> GymChip("$v", rir == v, { rir = if (rir == v) null else v }, kind = GymChipKind.Radio, description = "RIR $v") }
        }
        GymButton(
            text = if (index < plan.sets) "✓ Serie ${index + 1} de ${plan.sets}" else "✓ Serie extra",
            variant = if (index < plan.sets) GymButtonVariant.Primary else GymButtonVariant.Dark,
            onClick = { onLog(weightKg, reps, rir) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun Stepper(label: String, spokenName: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
        GymStepButton("−", "Bajar $spokenName", onMinus)
        Text(
            value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center,
            modifier = Modifier
                .width(88.dp)
                .semantics { liveRegion = LiveRegionMode.Polite; contentDescription = "$value $label" },
        )
        GymStepButton("+", "Subir $spokenName", onPlus)
        Text(label, style = MaterialTheme.typography.labelMedium, color = GymTheme.extended.textTertiary, modifier = Modifier.clearAndSetSemantics { })
    }
}

/** Día local (ISO) de un instante, para «entrenar normal hoy». */
private fun day(millis: Long): String =
    java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()

private fun clock(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
