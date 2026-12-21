package com.gymapp

import com.gymapp.feature.update.UpdatePrompt
import com.gymapp.feature.update.LocalUpdater
import com.gymapp.core.updater.UpdaterOwner
import com.gymapp.core.updater.Updater
import androidx.compose.runtime.CompositionLocalProvider
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.gymapp.core.data.DataContainer
import com.gymapp.core.data.DataContainerOwner
import com.gymapp.core.data.auth.AuthState
import com.gymapp.core.data.db.ProfileEntity
import com.gymapp.core.data.repository.OnboardingStep
import com.gymapp.core.data.repository.onboardingStep
import com.gymapp.core.data.repository.toRoutineRequest
import com.gymapp.core.designsystem.theme.GymTheme
import com.gymapp.feature.auth.AccountBar
import com.gymapp.feature.auth.AuthScreen
import com.gymapp.feature.onboarding.OnboardingScreen
import com.gymapp.feature.common.WeightUnit
import com.gymapp.feature.progress.ProgressScreen
import com.gymapp.feature.routine.RoutineTab
import com.gymapp.feature.session.LiveSessionScreen
import com.gymapp.feature.session.RestAlarm
import com.gymapp.feature.train.TrainScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // La app siempre es oscura: iconos claros en las barras aunque el sistema esté en modo claro
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        val container = (application as DataContainerOwner).dataContainer
        val updater = (application as UpdaterOwner).updater
        setContent {
            GymTheme {
                CompositionLocalProvider(LocalUpdater provides updater) {
                    AppRoot(container)
                    UpdatePrompt(updater)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        RestAlarm.appVisible = true
        val updater = (application as UpdaterOwner).updater
        // Al volver de Ajustes tras permitir la instalación, se sigue con ella
        if (updater.state.value is Updater.State.NeedsPermission) updater.startUpdate() else updater.checkIfStale()
    }

    override fun onStop() {
        RestAlarm.appVisible = false
        super.onStop()
    }
}

/** Envoltorio para distinguir "perfil cargando" (null) de "no hay perfil" (Loaded(null)). */
private data class Loaded(val profile: ProfileEntity?)

/** Navegación: acceso → onboarding (PAR-Q+ y cuestionario) → rutina. */
@Composable
private fun AppRoot(container: DataContainer) {
    val auth by container.auth.state.collectAsState(initial = AuthState.Loading)
    val localOnly by container.account.localOnly.collectAsState()
    val loaded by remember { container.profile.observe().map { Loaded(it) } }.collectAsState(initial = null)
    // Una vez abierto, el onboarding sigue en pantalla hasta que termina (aunque el perfil cambie a medias)
    var onboarding by rememberSaveable { mutableStateOf<OnboardingStep?>(null) }
    val syncedOnce by container.account.syncedOnce.collectAsState()
    var gaveUpWaiting by remember { mutableStateOf(false) }

    val signedOut = auth is AuthState.SignedOut && !localOnly
    val profile = loaded?.profile
    val step = loaded?.let { it.profile.onboardingStep() }

    // Con sesión en un móvil nuevo el perfil puede estar bajando: se espera a la primera
    // sincronización (máx. 10 s, p. ej. sin red) antes de pedir el onboarding otra vez.
    val waitingForCloud = auth is AuthState.SignedIn && !syncedOnce && !gaveUpWaiting
    LaunchedEffect(waitingForCloud) {
        if (waitingForCloud) {
            delay(10_000)
            gaveUpWaiting = true
        }
    }
    LaunchedEffect(step, signedOut, waitingForCloud) {
        if (!signedOut && !waitingForCloud && step != null && step != OnboardingStep.DONE && onboarding == null) onboarding = step
    }

    when {
        auth is AuthState.Loading || (!signedOut && loaded == null) -> Loading()
        !signedOut && onboarding == null && step != OnboardingStep.DONE && waitingForCloud -> Loading()
        signedOut -> AuthScreen(auth = container.auth, onUseLocalOnly = { container.account.setLocalOnly(true) })
        onboarding != null -> OnboardingScreen(
            container = container,
            profile = profile,
            start = onboarding!!,
            onFinished = { onboarding = null },
        )
        step != OnboardingStep.DONE -> Loading() // un instante, mientras LaunchedEffect abre el onboarding
        else -> MainTabs(
            container = container,
            profile = profile,
            signedIn = auth is AuthState.SignedIn,
            header = { AccountBar(auth, localOnly, container) },
            onRedoScreening = { onboarding = OnboardingStep.SCREENING },
        )
    }
}

private enum class Tab(val label: String, val icon: String) { TRAIN("Entrenar", "▶"), PROGRESS("Progreso", "↗"), ROUTINE("Rutina", "☰") }

/** Pestañas Entrenar / Rutina; la sesión en vivo ocupa toda la pantalla. */
@Composable
private fun MainTabs(
    container: DataContainer,
    profile: ProfileEntity?,
    signedIn: Boolean,
    header: @Composable () -> Unit,
    onRedoScreening: () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(Tab.TRAIN) }
    var sessionId by rememberSaveable { mutableStateOf<String?>(null) }
    val unit = WeightUnit.of(profile?.unitSystem)

    sessionId?.let { id ->
        LiveSessionScreen(container, id, unit, onClose = { sessionId = null })
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Text(t.icon) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).consumeWindowInsets(padding)) {
            when (tab) {
                Tab.TRAIN -> TrainScreen(container, header, onOpenSession = { sessionId = it })
                Tab.PROGRESS -> ProgressScreen(container, profile, unit, signedIn, header)
                Tab.ROUTINE -> RoutineTab(
                    container = container,
                    request = profile?.toRoutineRequest(),
                    header = header,
                    onRedoScreening = onRedoScreening,
                )
            }
        }
    }
}

@Composable
private fun Loading() {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        CircularProgressIndicator(Modifier.align(Alignment.Center))
    }
}
