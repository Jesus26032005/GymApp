package com.gymapp.feature.progress

import com.gymapp.core.engine.stats.MuscleMap
import com.gymapp.core.designsystem.component.GymButton
import com.gymapp.core.engine.session.TrendStatus
import com.gymapp.core.engine.session.PlateauDetector
import com.gymapp.core.designsystem.component.GymChipKind
import com.gymapp.feature.common.WhyButton
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gymapp.core.data.DataContainer
import com.gymapp.core.data.db.ProfileEntity
import com.gymapp.core.data.db.WorkoutEntity
import com.gymapp.core.data.repository.toRoutineRequest
import com.gymapp.core.designsystem.component.EvidenceBadge
import com.gymapp.core.designsystem.component.GymChip
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme
import com.gymapp.core.engine.RoutineGenerator
import com.gymapp.core.engine.stats.ExercisePoint
import com.gymapp.core.engine.stats.LoggedSet
import com.gymapp.core.engine.stats.PersonalRecord
import com.gymapp.core.engine.stats.RecordKind
import com.gymapp.core.engine.stats.TrainingStats
import com.gymapp.core.evidence.EvidenceCatalog
import com.gymapp.core.model.MuscleGroup
import com.gymapp.feature.common.WeightUnit
import com.gymapp.feature.common.formatNumber
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Pestaña "Progreso": constancia, volumen semanal frente al objetivo, récords e historial. */
@Composable
fun ProgressScreen(container: DataContainer, profile: ProfileEntity?, unit: WeightUnit, signedIn: Boolean, header: @Composable () -> Unit) {
    val sets by remember { container.workouts.observeLoggedSets() }.collectAsState(initial = emptyList())
    val workouts by remember { container.workouts.observeHistory() }.collectAsState(initial = emptyList())
    var exerciseId by rememberSaveable { mutableStateOf<String?>(null) }

    var page by rememberSaveable { mutableStateOf<String?>(null) } // "measurements" | "data"

    exerciseId?.let { id ->
        ExerciseDetail(sets, id, unit, onBack = { exerciseId = null })
        return
    }
    when (page) {
        "measurements" -> {
            MeasurementsScreen(container, unit, signedIn, onBack = { page = null })
            return
        }
        "data" -> {
            DataScreen(container, onBack = { page = null })
            return
        }
    }

    val zone = ZoneId.systemDefault()
    val now = System.currentTimeMillis()
    val finished = workouts.filter { it.endedAt != null }
    val consistency = remember(finished) { TrainingStats.consistency(finished.map { it.startedAt }, now, zone) }
    val records = remember(sets) { TrainingStats.records(sets) }
    val target = remember(profile) { profile?.toRoutineRequest()?.let { RoutineGenerator.generate(it) } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(GymSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.lg),
    ) {
        header()
        Text("Progreso", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)

        // Constancia frente a la OMS
        Card {
            val ok = consistency.sessionsThisWeek >= TrainingStats.WHO_MIN_SESSIONS
            Text("Esta semana", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "${consistency.sessionsThisWeek} de ${TrainingStats.WHO_MIN_SESSIONS} sesiones de fuerza" + if (ok) " ✓" else "",
                style = MaterialTheme.typography.titleLarge,
                color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                if (consistency.weekStreak > 0) "Racha: ${consistency.weekStreak} ${if (consistency.weekStreak == 1) "semana seguida" else "semanas seguidas"} cumpliendo el mínimo"
                else "Cumple el mínimo esta semana para empezar una racha",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Source(EvidenceCatalog.HEALTH_MIN_2D)
        }

        PlateauCard(container, sets, now)

        val thisWeek = TrainingStats.weekStart(now, zone)
        val muscleWeek = remember(sets, target, thisWeek) {
            MuscleMap.week(sets, thisWeek, now, zone, target?.targetSets?.toDouble(), target?.minimumSets?.toDouble())
        }
        MuscleMapCard(muscleWeek)

        // Volumen semanal por músculo
        var weeksAgo by rememberSaveable { mutableStateOf(0) }
        val weekStart = TrainingStats.weekStart(now, zone) - weeksAgo * WEEK_MS
        val volume = remember(sets, weekStart) { TrainingStats.weeklySetsByMuscle(sets, weekStart + WEEK_MS / 2, zone) }
        Card {
            Text("Volumen semanal", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
                GymChip("Esta semana", weeksAgo == 0, { weeksAgo = 0 }, kind = GymChipKind.Radio)
                GymChip("Anterior", weeksAgo == 1, { weeksAgo = 1 }, kind = GymChipKind.Radio, description = "Semana anterior")
            }
            MuscleGroup.entries.filter { it.major }.forEach { m ->
                VolumeBar(m.nameEs, volume.getValue(m), target?.targetSets?.toDouble(), target?.minimumSets?.toDouble())
            }
            Text(
                target?.let { "Objetivo de tu rutina: ${it.targetSets} series por músculo (mínimo ${it.minimumSets}). Las indirectas cuentan media." }
                    ?: "Las series indirectas cuentan como media serie.",
                style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.textTertiary,
            )
            Source(EvidenceCatalog.VOL_FRACTIONAL)
        }

        // Récords
        if (records.isNotEmpty()) {
            Text("RÉCORDS", style = MaterialTheme.typography.labelSmall, color = GymTheme.extended.textTertiary)
            Card {
                records.forEach { r ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { exerciseId = r.exercise.id }
                            .padding(vertical = GymSpacing.sm),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(r.exercise.nameEs, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                            Text(describe(r, unit), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(headline(r, unit), style = MaterialTheme.typography.titleMedium, color = GymTheme.extended.record)
                    }
                }
                Text(
                    "1RM estimado con la fórmula de Epley, solo con series de hasta ${TrainingStats.MAX_REPS_FOR_E1RM} repeticiones.",
                    style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.textTertiary,
                )
                Source(EvidenceCatalog.E1RM_ESTIMATE)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
            GymChip("Medidas corporales", false, { page = "measurements" }, kind = GymChipKind.Action)
            GymChip("Exportar / importar", false, { page = "data" }, kind = GymChipKind.Action)
        }

        // Historial
        if (finished.isNotEmpty()) {
            Text("HISTORIAL", style = MaterialTheme.typography.labelSmall, color = GymTheme.extended.textTertiary)
            finished.take(30).forEach { w -> WorkoutRow(w, sets.filter { it.workoutId == w.id }, unit) }
        } else {
            Text(
                "Cuando termines tu primer entreno verás aquí tu progreso.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private const val WEEK_MS = 7 * 24 * 60 * 60 * 1000L

@Composable
private fun VolumeBar(name: String, sets: Double, target: Double?, minimum: Double?) {
    val ok = minimum == null || sets >= minimum
    Column(verticalArrangement = Arrangement.spacedBy(GymSpacing.xs)) {
        Row {
            Text(name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            Text(
                formatNumber(sets) + (target?.let { " / " + formatNumber(it) } ?: "") + " series",
                style = MaterialTheme.typography.bodyMedium,
                color = if (ok) GymTheme.extended.evidence else GymTheme.extended.warning,
            )
        }
        if (target != null && target > 0) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(GymTheme.extended.surface2, MaterialTheme.shapes.small),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth((sets / target).coerceIn(0.0, 1.0).toFloat())
                        .fillMaxHeight()
                        .background(if (ok) GymTheme.extended.evidence else GymTheme.extended.warning, MaterialTheme.shapes.small),
                )
            }
        }
    }
}

@Composable
private fun WorkoutRow(workout: WorkoutEntity, sets: List<LoggedSet>, unit: WeightUnit) {
    var expanded by remember { mutableStateOf(false) }
    Card {
        Row(Modifier.clickable { expanded = !expanded }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(date(workout.startedAt), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "${minutes(workout)} min · ${sets.count { it.isWorking }} series · " +
                        "${formatNumber(unit.fromKg(sets.sumOf { (it.weightKg ?: 0.0) * (it.reps ?: 0) }))} ${unit.label}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(if (expanded) "▲" else "▼", color = GymTheme.extended.textTertiary)
        }
        if (expanded) {
            sets.groupBy { it.exercise.id }.values.forEach { group ->
                val unitReps = if (group.first().exercise.timed) "s" else ""
                Text(group.first().exercise.nameEs, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    group.joinToString(" · ") { s -> (s.weightKg?.let { unit.format(it) + " × " } ?: "") + "${s.reps ?: "–"}$unitReps" },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Evolución de un ejercicio: gráfica de su mejor marca por sesión y lista de sesiones. */
@Composable
private fun ExerciseDetail(sets: List<LoggedSet>, exerciseId: String, unit: WeightUnit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val points = remember(sets, exerciseId) { TrainingStats.exerciseHistory(sets, exerciseId) }
    val exercise = sets.firstOrNull { it.exercise.id == exerciseId }?.exercise
    val record = remember(sets, exerciseId) { TrainingStats.records(sets).firstOrNull { it.exercise.id == exerciseId } }
    val kind = record?.kind ?: RecordKind.REPS
    val values: List<Pair<ExercisePoint, Double>> = points.mapNotNull { p ->
        when (kind) {
            RecordKind.E1RM -> p.bestE1rmKg?.let { p to unit.fromKg(it) }
            RecordKind.WEIGHT -> p.topWeightKg?.let { p to unit.fromKg(it) }
            RecordKind.REPS -> p to p.bestReps.toDouble()
        }
    }
    val metric = when (kind) {
        RecordKind.E1RM -> "1RM estimado (${unit.label})"
        RecordKind.WEIGHT -> "Peso máximo (${unit.label})"
        RecordKind.REPS -> if (exercise?.timed == true) "Mejor serie (s)" else "Mejores repeticiones"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(GymSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.lg),
    ) {
        TextButton(onClick = onBack) { Text("← Progreso", color = GymTheme.extended.evidence) }
        Text(exercise?.nameEs ?: "Ejercicio", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Card {
            Text(metric.uppercase(), style = MaterialTheme.typography.labelSmall, color = GymTheme.extended.textTertiary)
            if (values.size >= 2) {
                LineChart(values.map { it.second }, metric)
                Row {
                    Text(date(values.first().first.date), style = MaterialTheme.typography.labelSmall, color = GymTheme.extended.textTertiary, modifier = Modifier.weight(1f))
                    Text(date(values.last().first.date), style = MaterialTheme.typography.labelSmall, color = GymTheme.extended.textTertiary)
                }
            } else {
                Text("Con dos sesiones o más verás aquí la evolución.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        values.asReversed().forEach { (p, v) ->
            Row {
                Text(date(p.date), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                Text(
                    "${p.sets} series · " + formatNumber(Math.round(v * 10) / 10.0) + if (kind == RecordKind.REPS) "" else " ${unit.label}",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun LineChart(values: List<Double>, metric: String) {
    val min = values.min()
    val max = values.max()
    val line = MaterialTheme.colorScheme.primary
    val grid = GymTheme.extended.surface2
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.height(160.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(formatNumber(Math.round(max * 10) / 10.0), style = MaterialTheme.typography.labelSmall, color = GymTheme.extended.textTertiary)
            Text(formatNumber(Math.round(min * 10) / 10.0), style = MaterialTheme.typography.labelSmall, color = GymTheme.extended.textTertiary)
        }
        Canvas(
            Modifier
                .weight(1f)
                .height(160.dp)
                .padding(start = GymSpacing.sm)
                .semantics {
                    contentDescription = "$metric: de ${formatNumber(Math.round(values.first() * 10) / 10.0)} " +
                        "a ${formatNumber(Math.round(values.last() * 10) / 10.0)} en ${values.size} sesiones"
                },
        ) {
            val span = (max - min).takeIf { it > 0 } ?: 1.0
            val pad = 6.dp.toPx()
            fun point(i: Int) = Offset(
                x = pad + (size.width - 2 * pad) * i / (values.size - 1),
                y = pad + (size.height - 2 * pad) * (1 - ((values[i] - min) / span).toFloat()),
            )
            drawLine(grid, Offset(0f, pad), Offset(size.width, pad), 1.dp.toPx())
            drawLine(grid, Offset(0f, size.height - pad), Offset(size.width, size.height - pad), 1.dp.toPx())
            val path = Path().apply {
                moveTo(point(0).x, point(0).y)
                for (i in 1 until values.size) lineTo(point(i).x, point(i).y)
            }
            drawPath(path, line, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            values.indices.forEach { drawCircle(line, radius = 3.5.dp.toPx(), center = point(it)) }
        }
    }
}

/** Estancamientos y semana de descarga (PLAN.md §3.3, DELOAD_4_8). Sin nada que decir, no ocupa sitio. */
@Composable
private fun PlateauCard(container: DataContainer, sets: List<LoggedSet>, now: Long) {
    val deloadUntil by container.training.deloadUntil.collectAsState()
    val snoozedUntil by container.training.snoozedUntil.collectAsState()
    val trends = remember(sets) { PlateauDetector.trends(sets, now) }
    val stuck = trends.filter { it.status == TrendStatus.STALLED || it.status == TrendStatus.REGRESSING }
    val advice = remember(trends) { PlateauDetector.deloadAdvice(trends) }
    val deloading = (deloadUntil ?: 0L) > now

    if (deloading) {
        Card {
            Text("Semana de descarga", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "Hasta el ${dayMonth(deloadUntil!!)}: la mitad de series, un 10 % menos de carga y lejos del fallo. " +
                    "Después vuelves a tu rutina normal.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Source(EvidenceCatalog.DELOAD_4_8)
            TextButton(onClick = { container.training.endDeload() }) { Text("Terminar la descarga ya", color = GymTheme.extended.evidence) }
        }
        return
    }
    if (stuck.isEmpty()) return
    Card {
        Text("Estancamientos", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        stuck.forEach { t ->
            Text(
                "${t.exercise.nameEs}: " + if (t.status == TrendStatus.REGRESSING) "rindes menos que antes" else "${t.sessionsWithoutProgress} sesiones sin mejorar",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (advice != null && snoozedUntil <= now) {
            Text(advice.textEs, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Source(advice.ruleCode)
            GymButton("Empezar una semana de descarga", onClick = { container.training.startDeload() }, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { container.training.snooze() }) { Text("Ahora no", color = GymTheme.extended.textTertiary) }
        } else {
            Text(
                "Prueba a bajar la carga un 10 % y volver a subir, o cambia el ejercicio por una variante desde el editor de la rutina.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Source(EvidenceCatalog.DELOAD_4_8)
        }
    }
}

private fun dayMonth(millis: Long): String =
    java.time.Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
        .format(DateTimeFormatter.ofPattern("d 'de' MMMM", Locale.forLanguageTag("es")))

@Composable
private fun Source(ruleCode: String) {
    val rule = EvidenceCatalog.get(ruleCode)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
        EvidenceBadge(rule.level)
        Text(rule.citation, style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.textTertiary, modifier = Modifier.weight(1f))
        WhyButton(listOf(ruleCode))
    }
}

@Composable
internal fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
            .padding(GymSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.sm),
    ) { content() }
}

internal fun headline(r: PersonalRecord, unit: WeightUnit): String = when (r.kind) {
    RecordKind.E1RM, RecordKind.WEIGHT -> formatNumber(Math.round(unit.fromKg(r.value) * 10) / 10.0) + " " + unit.label
    RecordKind.REPS -> "${r.reps}" + if (r.exercise.timed) " s" else " reps"
}

internal fun describe(r: PersonalRecord, unit: WeightUnit): String {
    val set = (r.weightKg?.takeIf { it > 0 }?.let { unit.format(it) + " × " } ?: "") + r.reps
    val what = when (r.kind) {
        RecordKind.E1RM -> "1RM estimado · $set"
        RecordKind.WEIGHT -> "Peso máximo · $set"
        RecordKind.REPS -> "Mejor serie"
    }
    return "$what · ${date(r.date)}"
}

private val es = Locale.forLanguageTag("es")
private fun date(ms: Long) = DateTimeFormatter.ofPattern("d MMM yyyy", es).format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))
private fun minutes(w: WorkoutEntity) = (((w.endedAt ?: w.startedAt) - w.startedAt) / 60_000).toInt()
