package com.gymapp.feature.progress

import com.gymapp.core.designsystem.component.GymChipKind
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.gymapp.core.data.DataContainer
import com.gymapp.core.data.db.BodyMeasurementEntity
import com.gymapp.core.data.repository.MeasurementInput
import com.gymapp.core.designsystem.component.GymButton
import com.gymapp.core.designsystem.component.GymChip
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme
import com.gymapp.feature.common.WeightUnit
import com.gymapp.feature.common.formatNumber
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class Metric(val label: String, val unit: String, val get: (BodyMeasurementEntity) -> Double?) {
    WEIGHT("Peso", "kg", { it.weightKg }),
    FAT("% grasa", "%", { it.bodyFatPct }),
    WAIST("Cintura", "cm", { it.waistCm }),
    HIP("Cadera", "cm", { it.hipCm }),
    CHEST("Pecho", "cm", { it.chestCm }),
    ARM("Brazo", "cm", { it.armCm }),
    THIGH("Muslo", "cm", { it.thighCm }),
}

/**
 * Medidas corporales: registro, gráfica por medida e historial. Por defecto solo en el móvil;
 * la sincronización con la cuenta es opcional y desactivarla borra la copia del servidor.
 */
@Composable
fun MeasurementsScreen(container: DataContainer, unit: WeightUnit, signedIn: Boolean, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()
    val rows by remember { container.measurements.observeAll() }.collectAsState(initial = emptyList())
    val syncOn by container.account.syncMeasurements.collectAsState()
    var metric by rememberSaveable { mutableStateOf(Metric.WEIGHT) }
    var editing by remember { mutableStateOf<BodyMeasurementEntity?>(null) }
    var adding by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(GymSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.lg),
    ) {
        TextButton(onClick = onBack) { Text("← Progreso", color = GymTheme.extended.evidence) }
        Text("Medidas corporales", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Text(
            "Útiles para ver tendencias, no para juzgar un día suelto: el peso varía de un día a otro con el agua y la comida.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        GymButton("+ Nueva medición", onClick = { adding = true }, modifier = Modifier.fillMaxWidth())

        val withMetric = rows.filter { metric.get(it) != null }.sortedBy { it.measuredOn }
        val available = Metric.entries.filter { m -> rows.any { m.get(it) != null } }
        if (available.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
                available.take(4).forEach { m -> GymChip(m.label, m == metric, { metric = m }, kind = GymChipKind.Radio) }
            }
            if (available.size > 4) {
                Row(horizontalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
                    available.drop(4).forEach { m -> GymChip(m.label, m == metric, { metric = m }, kind = GymChipKind.Radio) }
                }
            }
            Card {
                val values = withMetric.map { display(metric, metric.get(it)!!, unit) }
                Text("${metric.label} (${unitLabel(metric, unit)})".uppercase(), style = MaterialTheme.typography.labelSmall, color = GymTheme.extended.textTertiary)
                if (values.size >= 2) {
                    LineChart(values, metric.label)
                    val change = values.last() - values.first()
                    Text(
                        "${signed(change)} ${unitLabel(metric, unit)} desde el ${date(withMetric.first().measuredOn)}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text("Con dos mediciones o más verás la tendencia.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        rows.forEach { r ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium)
                    .clickable { editing = r }
                    .padding(GymSpacing.md),
            ) {
                Text(date(r.measuredOn), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(0.35f))
                Text(
                    Metric.entries.mapNotNull { m -> m.get(r)?.let { "${m.label} ${formatNumber(round1(display(m, it, unit)))}" } }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.65f),
                )
            }
        }

        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Guardar también en mi cuenta", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        when {
                            !signedIn -> "Necesitas iniciar sesión. Ahora mismo solo están en este móvil."
                            syncOn -> "Se suben a tu cuenta (solo tú puedes verlas). Al desactivarlo se borran del servidor."
                            else -> "Solo en este móvil: si lo pierdes o cierras sesión, se pierden. Puedes exportarlas a CSV."
                        },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = syncOn, enabled = signedIn, onCheckedChange = { on -> scope.launch { container.setMeasurementSync(on) } })
            }
        }
    }

    if (adding || editing != null) {
        MeasurementDialog(
            unit = unit,
            initial = editing,
            onSave = { input ->
                val id = editing?.id
                adding = false
                editing = null
                scope.launch { container.measurements.save(input, id) }
            },
            onDelete = editing?.let { e ->
                {
                    editing = null
                    scope.launch { container.measurements.delete(e.id) }
                    Unit
                }
            },
            onDismiss = { adding = false; editing = null },
        )
    }
}

@Composable
private fun MeasurementDialog(
    unit: WeightUnit,
    initial: BodyMeasurementEntity?,
    onSave: (MeasurementInput) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var dateText by remember { mutableStateOf(initial?.measuredOn ?: LocalDate.now().toString()) }
    val fields = remember {
        Metric.entries.associateWith { m ->
            mutableStateOf(initial?.let { m.get(it) }?.let { formatNumber(round1(display(m, it, unit))) } ?: "")
        }
    }
    fun value(m: Metric): Double? = fields.getValue(m).value.replace(',', '.').toDoubleOrNull()?.let { toStored(m, it, unit) }
    val date = runCatching { LocalDate.parse(dateText) }.getOrNull()
    val input = date?.let {
        MeasurementInput(
            it, value(Metric.WEIGHT), value(Metric.FAT), value(Metric.WAIST), value(Metric.HIP),
            value(Metric.CHEST), value(Metric.ARM), value(Metric.THIGH),
        )
    }
    val errors = when {
        date == null -> listOf("Fecha con formato aaaa-mm-dd")
        input!!.isEmpty -> listOf("Rellena al menos una medida")
        else -> input.errors()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nueva medición" else "Editar medición") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
                OutlinedTextField(value = dateText, onValueChange = { dateText = it.take(10) }, label = { Text("Fecha (aaaa-mm-dd)") }, singleLine = true)
                Metric.entries.forEach { m ->
                    OutlinedTextField(
                        value = fields.getValue(m).value,
                        onValueChange = { v -> fields.getValue(m).value = v.filter { it.isDigit() || it == ',' || it == '.' }.take(6) },
                        label = { Text("${m.label} (${unitLabel(m, unit)})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
                errors.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.warning) }
            }
        },
        confirmButton = { TextButton(enabled = errors.isEmpty(), onClick = { onSave(input!!) }) { Text("Guardar") } },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text("Borrar", color = GymTheme.extended.textTertiary) }
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        },
    )
}

/** Peso en la unidad del perfil; % y cm sin cambios (pulgadas fuera del alcance por ahora). */
private fun display(m: Metric, stored: Double, unit: WeightUnit) = if (m == Metric.WEIGHT) unit.fromKg(stored) else stored
private fun toStored(m: Metric, shown: Double, unit: WeightUnit) = if (m == Metric.WEIGHT) unit.toKg(shown) else shown
private fun unitLabel(m: Metric, unit: WeightUnit) = if (m == Metric.WEIGHT) unit.label else m.unit
private fun round1(v: Double) = Math.round(v * 10) / 10.0
private fun signed(v: Double) = (if (v > 0) "+" else "") + formatNumber(round1(v))

private val es = Locale.forLanguageTag("es")
private fun date(iso: String) = DateTimeFormatter.ofPattern("d MMM yyyy", es).format(LocalDate.parse(iso))
