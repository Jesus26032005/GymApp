package com.gymapp.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.gymapp.core.data.auth.AuthOutcome
import com.gymapp.core.data.auth.AuthRepository
import com.gymapp.core.data.auth.AuthValidation
import com.gymapp.core.designsystem.component.GymButton
import com.gymapp.core.designsystem.component.GymButtonVariant
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme
import kotlinx.coroutines.launch

/**
 * Acceso: Google, correo y contraseña, invitado (cuenta anónima que sincroniza) o
 * "solo en este móvil" (sin cuenta, nada sale del dispositivo).
 */
@Composable
fun AuthScreen(auth: AuthRepository, onUseLocalOnly: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun submit(action: suspend () -> AuthOutcome?) {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            message = when (val outcome = action()) {
                is AuthOutcome.Error -> outcome.messageEs
                AuthOutcome.CheckEmail -> "Te enviamos un correo. Abre el enlace para confirmar la cuenta y luego entra aquí."
                AuthOutcome.Success, null -> null // la navegación reacciona al cambio de sesión
            }
            busy = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(GymSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(GymSpacing.md),
    ) {
        Text("GymApp", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Text(
            "Entra para guardar tus rutinas y entrenos en la nube y usarlos en otros móviles.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (GoogleSignIn.isConfigured) {
            GymButton(
                text = "Continuar con Google",
                enabled = !busy,
                onClick = { submit { GoogleSignIn.signIn(context, auth) } },
                modifier = Modifier.fillMaxWidth(),
            )
            Text("o con tu correo", style = MaterialTheme.typography.labelMedium, color = GymTheme.extended.textTertiary)
        }

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Correo") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Contraseña (mínimo ${AuthValidation.MIN_PASSWORD} caracteres)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        GymButton(
            text = if (busy) "Un momento…" else "Entrar",
            enabled = !busy,
            onClick = { submit { auth.signInWithEmail(email, password) } },
            modifier = Modifier.fillMaxWidth(),
        )
        GymButton(
            text = "Crear cuenta",
            enabled = !busy,
            variant = GymButtonVariant.Secondary,
            onClick = { submit { auth.signUpWithEmail(email, password) } },
            modifier = Modifier.fillMaxWidth(),
        )

        message?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = GymTheme.extended.warning)
        }

        GymButton(
            text = "Probar sin registrarme",
            enabled = !busy,
            variant = GymButtonVariant.Dark,
            onClick = { submit { auth.signInAnonymously() } },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "Crea una cuenta de invitado que sincroniza. Más tarde puedes añadirle tu correo sin perder nada.",
            style = MaterialTheme.typography.bodySmall,
            color = GymTheme.extended.textTertiary,
        )
        TextButton(onClick = onUseLocalOnly, enabled = !busy) {
            Text("Usar solo en este móvil, sin cuenta", color = GymTheme.extended.evidence)
        }
    }
}
