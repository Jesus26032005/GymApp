package com.gymapp.feature.progress

import com.gymapp.BuildConfig
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import android.content.Context
import android.net.Uri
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.gymapp.core.data.DataContainer
import com.gymapp.core.data.transfer.CsvFormat
import com.gymapp.core.data.transfer.WorkoutCsv
import com.gymapp.core.data.transfer.WorkoutImport
import com.gymapp.core.designsystem.component.GymButton
import com.gymapp.core.designsystem.component.GymButtonVariant
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

private const val MAX_IMPORT_BYTES = 20L * 1024 * 1024

/** Exportar e importar (CSV). El archivo siempre lo elige el usuario con el selector del sistema. */
@Composable
fun DataScreen(container: DataContainer, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pendingText by remember { mutableStateOf<String?>(null) }
    var pounds by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<WorkoutImport?>(null) }

    fun launchTask(block: suspend () -> String) {
        busy = true
        scope.launch {
            message = try {
                block()
            } catch (e: IllegalArgumentException) {
                e.message ?: "No se pudo leer el archivo"
            } catch (e: Exception) {
                "Error: ${e.message ?: e.javaClass.simpleName}"
            }
            busy = false
        }
    }

    val exportWorkouts = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        launchTask { writeText(context, uri, container.dataTransfer.exportWorkouts()); "Entrenos exportados" }
    }
    val exportMeasurements = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        launchTask { writeText(context, uri, container.dataTransfer.exportMeasurements()); "Medidas exportadas" }
    }
    val exportAll = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        launchTask { writeText(context, uri, container.dataTransfer.exportAll(BuildConfig.VERSION_NAME)); "Todos tus datos exportados" }
    }
    val importWorkouts = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        launchTask {
            val text = readText(context, uri)
            val parsed = withContext(Dispatchers.Default) { WorkoutCsv.parse(text, ZoneId.systemDefault()) }
            pendingText = text
            pounds = false
            preview = parsed
            "Revisa lo que se va a importar"
        }
    }
    val importMeasurements = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        launchTask {
            val (ok, skipped) = container.dataTransfer.importMeasurements(readText(context, uri))
            "$ok medidas importadas" + if (skipped > 0) " · $skipped filas omitidas" else ""
        }
    }
    val csvTypes = arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/csv", "application/vnd.ms-excel")
    val today = LocalDate.now()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(GymSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.lg),
    ) {
        TextButton(onClick = onBack) { Text("← Progreso", color = GymTheme.extended.evidence) }
        Text("Tus datos", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Text(
            "Tus datos son tuyos: expórtalos cuando quieras en CSV (se abre con cualquier hoja de cálculo).",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Card {
            Text("Exportar", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            GymButton("Entrenos (CSV)", enabled = !busy, onClick = { exportWorkouts.launch("gymapp-entrenos-$today.csv") }, modifier = Modifier.fillMaxWidth())
            GymButton(
                "Medidas corporales (CSV)", enabled = !busy, variant = GymButtonVariant.Secondary,
                onClick = { exportMeasurements.launch("gymapp-medidas-$today.csv") }, modifier = Modifier.fillMaxWidth(),
            )
            GymButton(
                "Todos mis datos (JSON)", enabled = !busy, variant = GymButtonVariant.Secondary,
                onClick = { exportAll.launch("gymapp-datos-$today.json") }, modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "El JSON incluye perfil, rutinas, entrenos y medidas: una copia completa de lo que guarda la app.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Card {
            Text("Importar", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "Entrenos desde Strong, Hevy o un CSV de GymApp. Antes de guardar verás un resumen. " +
                    "Importar dos veces el mismo archivo no duplica entrenos.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            GymButton("Entrenos", enabled = !busy, onClick = { importWorkouts.launch(csvTypes) }, modifier = Modifier.fillMaxWidth())
            GymButton(
                "Medidas corporales", enabled = !busy, variant = GymButtonVariant.Secondary,
                onClick = { importMeasurements.launch(csvTypes) }, modifier = Modifier.fillMaxWidth(),
            )
        }

        message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = GymTheme.extended.evidence) }
    }

    preview?.let { p ->
        AlertDialog(
            onDismissRequest = { preview = null },
            title = { Text("Importar de ${p.format.labelEs}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
                    Text("${p.workouts.size} entrenos · ${p.setCount} series")
                    if (p.format == CsvFormat.STRONG) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().toggleable(value = pounds, role = Role.Checkbox, onValueChange = { lb ->
                                pounds = lb
                                pendingText?.let { preview = WorkoutCsv.parse(it, ZoneId.systemDefault(), poundsIfUnknown = lb) }
                            }),
                        ) {
                            Checkbox(checked = pounds, onCheckedChange = null)
                            Text("Mi Strong estaba en libras (lb)", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (p.unmatched.isNotEmpty()) {
                        Text(
                            "Sin equivalencia en el catálogo (se omiten ${p.unmatched.values.sum()} series):",
                            style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.warning,
                        )
                        p.unmatched.entries.sortedByDescending { it.value }.take(15).forEach { (name, n) ->
                            Text("• $name ($n)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (p.unmatched.size > 15) Text("… y ${p.unmatched.size - 15} más", style = MaterialTheme.typography.bodySmall)
                    }
                    if (p.skippedRows > 0) {
                        Text("${p.skippedRows} filas sin repeticiones ni tiempo (p. ej. cardio por distancia) se omiten.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = p.setCount > 0, onClick = {
                    preview = null
                    pendingText = null
                    launchTask { "${container.dataTransfer.importWorkouts(p)} entrenos importados" }
                }) { Text("Importar") }
            },
            dismissButton = {
                TextButton(onClick = {
                    preview = null
                    pendingText = null
                    message = null
                }) { Text("Cancelar") }
            },
        )
    }
}

private suspend fun readText(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    resolver.openInputStream(uri)?.use { input ->
        val bytes = input.readNBytesCompat(MAX_IMPORT_BYTES + 1)
        require(bytes.size <= MAX_IMPORT_BYTES) { "El archivo es demasiado grande (máximo 20 MB)" }
        String(bytes, Charsets.UTF_8)
    } ?: throw IllegalArgumentException("No se pudo abrir el archivo")
}

private suspend fun writeText(context: Context, uri: Uri, text: String) = withContext(Dispatchers.IO) {
    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        ?: throw IllegalArgumentException("No se pudo crear el archivo")
}

/** InputStream.readNBytes es de API 33; esta versión sirve desde API 26. */
private fun java.io.InputStream.readNBytesCompat(limit: Long): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    while (total < limit) {
        val n = read(buffer, 0, minOf(buffer.size.toLong(), limit - total).toInt())
        if (n < 0) break
        out.write(buffer, 0, n)
        total += n
    }
    return out.toByteArray()
}
