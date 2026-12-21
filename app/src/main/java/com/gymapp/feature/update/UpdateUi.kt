package com.gymapp.feature.update

import android.content.ActivityNotFoundException
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme
import com.gymapp.core.updater.ReleaseInfo
import com.gymapp.core.updater.Updater
import com.gymapp.core.updater.Updater.State

val LocalUpdater = staticCompositionLocalOf<Updater?> { null }

/**
 * Diálogo de actualización. Si la versión instalada ya no está soportada no se puede cerrar,
 * pero solo aparece cuando el servidor lo confirma: sin red la app sigue funcionando.
 */
@Composable
fun UpdatePrompt(updater: Updater) {
    val state by updater.state.collectAsState()
    val prompt by updater.prompt.collectAsState()
    val context = LocalContext.current
    if (!prompt) return

    val mandatory = when (val s = state) {
        is State.Available -> s.mandatory
        is State.Downloading -> s.mandatory
        is State.NeedsPermission -> s.mandatory
        is State.Installing -> s.mandatory
        is State.Failed -> s.mandatory
        else -> false
    }
    val busy = state is State.Downloading || state is State.Installing || state is State.Checking

    AlertDialog(
        onDismissRequest = { if (!mandatory && !busy) updater.dismiss() },
        properties = DialogProperties(dismissOnBackPress = !mandatory && !busy, dismissOnClickOutside = !mandatory && !busy),
        title = {
            Text(
                when (val s = state) {
                    is State.UpToDate -> "Tienes la última versión"
                    is State.Checking -> "Buscando actualizaciones…"
                    is State.Failed -> "No se pudo actualizar"
                    else -> if (mandatory) "Actualización necesaria" else "GymApp ${release(s)?.versionName.orEmpty()} disponible"
                },
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
                when (val s = state) {
                    is State.UpToDate -> Text("GymApp ${updater.currentName} es la versión más reciente.")
                    is State.Checking -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    is State.Available -> {
                        if (s.mandatory) Text("Esta versión ya no es compatible con el servidor. Actualiza para seguir sincronizando.")
                        Changelog(s.release)
                    }
                    is State.Downloading -> {
                        Text("Descargando ${s.release.versionName}…")
                        val p = s.progress
                        if (p == null) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        else LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                    }
                    is State.NeedsPermission -> Text(
                        "Android pide que permitas a GymApp instalar sus propias actualizaciones. " +
                            "Actívalo en Ajustes y vuelve: la instalación seguirá sola.",
                    )
                    is State.Installing -> Text("Confirma la instalación en la ventana de Android. La app se reiniciará al terminar.")
                    is State.Failed -> Text(s.message)
                    State.Idle -> Unit
                }
                Text(
                    "Se comprueba la huella SHA-256 y la firma del archivo antes de instalarlo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = GymTheme.extended.textTertiary,
                )
            }
        },
        confirmButton = {
            when (val s = state) {
                is State.Available -> TextButton(onClick = updater::startUpdate) { Text("Actualizar") }
                is State.Failed -> if (s.release != null) TextButton(onClick = updater::startUpdate) { Text("Reintentar") }
                is State.NeedsPermission -> TextButton(onClick = {
                    try {
                        context.startActivity(updater.permissionIntent())
                    } catch (_: ActivityNotFoundException) {
                        updater.startUpdate()
                    }
                }) { Text("Abrir Ajustes") }
                is State.Downloading -> TextButton(onClick = updater::cancel) { Text("Cancelar") }
                is State.UpToDate -> TextButton(onClick = updater::dismiss) { Text("Vale") }
                else -> Unit
            }
        },
        dismissButton = {
            if (!mandatory && !busy && state !is State.UpToDate) {
                TextButton(onClick = updater::dismiss) { Text(if (state is State.Failed) "Cerrar" else "Más tarde") }
            }
        },
    )
}

@Composable
private fun Changelog(release: ReleaseInfo) {
    val text = release.changelogEs?.takeIf { it.isNotBlank() } ?: return
    Text("Novedades", style = MaterialTheme.typography.labelLarge)
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
    )
}

private fun release(state: State): ReleaseInfo? = when (state) {
    is State.Available -> state.release
    is State.Downloading -> state.release
    is State.NeedsPermission -> state.release
    is State.Installing -> state.release
    is State.Failed -> state.release
    else -> null
}

/** Versión instalada y comprobación manual (al pie de la pestaña Rutina). */
@Composable
fun VersionRow(modifier: Modifier = Modifier) {
    val updater = LocalUpdater.current ?: return
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "GymApp ${updater.currentName}",
            style = MaterialTheme.typography.bodySmall,
            color = GymTheme.extended.textTertiary,
            modifier = Modifier.weight(1f),
        )
        if (updater.enabled) TextButton(onClick = { updater.check(manual = true) }) { Text("Buscar actualizaciones") }
    }
}
