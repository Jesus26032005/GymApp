package com.gymapp.feature.about

import com.gymapp.feature.health.DebugHealth
import com.gymapp.core.data.health.HealthAvailability
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.health.connect.client.PermissionController
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.gymapp.BuildConfig
import com.gymapp.core.data.DataContainer
import com.gymapp.core.data.auth.AuthOutcome
import com.gymapp.core.data.auth.AuthState
import com.gymapp.core.data.auth.DELETE_CONFIRMATION
import com.gymapp.core.designsystem.component.GymButton
import com.gymapp.core.designsystem.component.GymButtonVariant
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme
import com.gymapp.feature.progress.Card
import com.gymapp.feature.update.VersionRow
import kotlinx.coroutines.launch

private enum class AboutPage { HOME, PRIVACY, TERMS }

/** Acerca de, documentos legales y borrado de datos (PLAN.md §9). */
@Composable
fun AboutScreen(container: DataContainer, onBack: () -> Unit, onOpenSources: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(AboutPage.HOME) }
    when (page) {
        AboutPage.PRIVACY -> LegalScreen("privacidad.md", onBack = { page = AboutPage.HOME })
        AboutPage.TERMS -> LegalScreen("terminos.md", onBack = { page = AboutPage.HOME })
        AboutPage.HOME -> AboutHome(container, onBack, onOpenSources, onOpen = { page = it })
    }
}

@Composable
private fun AboutHome(container: DataContainer, onBack: () -> Unit, onOpenSources: () -> Unit, onOpen: (AboutPage) -> Unit) {
    BackHandler(onBack = onBack)
    val auth by container.auth.state.collectAsState(initial = AuthState.Loading)
    var deleting by remember { mutableStateOf(false) }
    val signedIn = auth as? AuthState.SignedIn

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(GymSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.lg),
    ) {
        TextButton(onClick = onBack) { Text("← Rutina", color = GymTheme.extended.evidence) }
        Text("Acerca de y privacidad", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)

        Card {
            Text("GymApp", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "Entrenamiento de fuerza con recomendaciones basadas en evidencia. Sin publicidad ni rastreo.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            VersionRow()
            if (BuildConfig.DEBUG) Text("Versión de depuración", style = MaterialTheme.typography.bodySmall, color = GymTheme.extended.warning)
        }

        Card {
            Text("Aviso de salud", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "GymApp no sustituye el consejo médico ni el de un profesional del ejercicio. Si tienes una enfermedad, " +
                    "una lesión o respondiste «sí» en el cuestionario de salud, consulta antes de empezar.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            GymButton("¿En qué se basa GymApp?", onClick = onOpenSources, variant = GymButtonVariant.Dark, modifier = Modifier.fillMaxWidth())
        }

        Card {
            Text("Documentos", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            GymButton("Política de privacidad", onClick = { onOpen(AboutPage.PRIVACY) }, variant = GymButtonVariant.Secondary, modifier = Modifier.fillMaxWidth())
            GymButton("Términos de uso", onClick = { onOpen(AboutPage.TERMS) }, variant = GymButtonVariant.Secondary, modifier = Modifier.fillMaxWidth())
        }

        HealthConnectCard(container)

        Card {
            Text("Tus datos", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "Para llevarte una copia: Progreso ▸ Exportar / importar ▸ Todos mis datos (JSON).",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                if (signedIn != null) {
                    "Borrar la cuenta elimina del servidor y de este móvil tu perfil, rutinas, entrenos y medidas. No se puede deshacer."
                } else {
                    "Sin cuenta, tus datos solo están en este móvil. Borrarlos no se puede deshacer."
                },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = { deleting = true }) {
                Text(if (signedIn != null) "Borrar mi cuenta" else "Borrar los datos de este móvil", color = MaterialTheme.colorScheme.error)
            }
        }

        Card {
            Text("Créditos", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "Recomendaciones basadas en la OMS, el ACSM y los estudios citados en cada «¿Por qué?». " +
                    "Hecha con software libre: Kotlin, Jetpack Compose, Room y WorkManager (Apache 2.0), supabase-kt (MIT) y Ktor (Apache 2.0).",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (deleting) {
        DeleteDialog(
            container = container,
            hasAccount = signedIn != null,
            onDismiss = { deleting = false },
        )
    }
}

/** Conectar o desconectar Health Connect (solo si el móvil lo tiene). */
@Composable
private fun HealthConnectCard(container: DataContainer) {
    val scope = rememberCoroutineScope()
    var tick by remember { mutableIntStateOf(0) }
    var connected by remember { mutableStateOf<Boolean?>(null) }
    val available = remember { container.health.availability() == HealthAvailability.AVAILABLE }
    LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose { } }
    LaunchedEffect(tick) { connected = if (available) container.health.granted().isNotEmpty() else null }
    val connect = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { tick++ }
    val isConnected = connected ?: return

    Card {
        Text("Health Connect", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(
            if (isConnected) {
                "Conectado: GymApp lee tu sueño, tu VFC y tu pulso en reposo para la recuperación del día. No guarda esos datos, solo la puntuación de cada entreno."
            } else {
                "Sin conectar. Si lo conectas, GymApp ajusta el número de series a cómo has dormido y te has recuperado."
            },
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (isConnected) {
            TextButton(onClick = { scope.launch { container.health.disconnect(); tick++ } }) {
                Text("Desconectar Health Connect", color = MaterialTheme.colorScheme.error)
            }
        } else {
            GymButton(
                "Conectar Health Connect", variant = GymButtonVariant.Secondary, modifier = Modifier.fillMaxWidth(),
                onClick = { container.health.connectRequested(); connect.launch(container.health.readPermissions + DebugHealth.writePermissions) },
            )
        }
    }
}

@Composable
private fun DeleteDialog(container: DataContainer, hasAccount: Boolean, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var typed by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val confirmed = typed.trim().equals(DELETE_CONFIRMATION, ignoreCase = true)

    AlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        title = { Text(if (hasAccount) "¿Borrar tu cuenta?" else "¿Borrar los datos de este móvil?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
                Text(
                    if (hasAccount) {
                        "Se borrarán para siempre tu cuenta y todo lo guardado en el servidor y en este móvil. " +
                            "Si quieres conservar una copia, expórtala antes."
                    } else {
                        "Se borrarán para siempre tu perfil, rutinas, entrenos y medidas de este móvil. " +
                            "Si quieres conservar una copia, expórtala antes."
                    },
                )
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it.take(20) },
                    singleLine = true,
                    enabled = !working,
                    label = { Text("Escribe $DELETE_CONFIRMATION para confirmar") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (working) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = confirmed && !working,
                onClick = {
                    working = true
                    error = null
                    scope.launch {
                        if (hasAccount) {
                            when (val outcome = container.auth.deleteAccount()) {
                                AuthOutcome.Success -> Unit // la app vuelve sola a la pantalla de acceso
                                is AuthOutcome.Error -> error = outcome.messageEs
                                else -> Unit
                            }
                        } else {
                            container.account.wipe()
                        }
                        working = false
                    }
                },
            ) { Text("Borrar", color = if (confirmed && !working) MaterialTheme.colorScheme.error else GymTheme.extended.textTertiary) }
        },
        dismissButton = { TextButton(enabled = !working, onClick = onDismiss) { Text("Cancelar") } },
    )
}
