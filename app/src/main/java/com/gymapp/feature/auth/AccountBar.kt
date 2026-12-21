package com.gymapp.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.gymapp.core.data.DataContainer
import com.gymapp.core.data.auth.AuthOutcome
import com.gymapp.core.data.auth.AuthState
import com.gymapp.core.designsystem.theme.GymSpacing
import com.gymapp.core.designsystem.theme.GymTheme
import kotlinx.coroutines.launch

/** Estado de la cuenta y sus acciones: añadir correo (invitado), cerrar sesión, iniciar sesión (modo local). */
@Composable
fun AccountBar(state: AuthState, localOnly: Boolean, container: DataContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmSignOut by remember { mutableStateOf(false) }
    var pendingAtSignOut by remember { mutableIntStateOf(0) }
    var upgrading by remember { mutableStateOf(false) }

    val label = when {
        state is AuthState.SignedIn && state.isAnonymous -> "Invitado"
        state is AuthState.SignedIn -> state.email ?: "Con sesión"
        state is AuthState.Unavailable -> "Sin servidor configurado: solo en este móvil"
        localOnly -> "Sin cuenta: solo en este móvil"
        else -> ""
    }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = GymTheme.extended.textTertiary, modifier = Modifier.weight(1f))
        when {
            state is AuthState.SignedIn -> {
                if (state.isAnonymous) {
                    TextButton(onClick = { upgrading = true }) { Text("Añadir correo", color = GymTheme.extended.evidence) }
                }
                TextButton(onClick = {
                    scope.launch {
                        pendingAtSignOut = container.account.pendingChanges()
                        confirmSignOut = true
                    }
                }) { Text("Salir", color = GymTheme.extended.evidence) }
            }
            localOnly && container.auth.isAvailable -> {
                TextButton(onClick = { container.account.setLocalOnly(false) }) { Text("Iniciar sesión", color = GymTheme.extended.evidence) }
            }
        }
    }

    if (confirmSignOut && state is AuthState.SignedIn) {
        val anonymousLoss = state.isAnonymous
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("¿Cerrar sesión?") },
            text = {
                Text(
                    buildString {
                        append("Se borrarán los datos de este móvil. ")
                        if (anonymousLoss) append("Eres invitado: no podrás volver a esta cuenta. ")
                        else append("Lo sincronizado sigue en tu cuenta. ")
                        if (pendingAtSignOut > 0) append("Hay $pendingAtSignOut cambios sin sincronizar que se perderán.")
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmSignOut = false
                    scope.launch {
                        container.auth.signOut()
                        GoogleSignIn.clear(context)
                    }
                }) { Text("Cerrar sesión") }
            },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancelar") } },
        )
    }

    if (upgrading) UpgradeDialog(container, onDone = { upgrading = false })
}

@Composable
private fun UpgradeDialog(container: DataContainer, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Guardar tu progreso") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(GymSpacing.sm)) {
                Text("Tu cuenta de invitado pasará a ser permanente, con los mismos datos.")
                OutlinedTextField(email, { email = it }, label = { Text("Correo") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                OutlinedTextField(password, { password = it }, label = { Text("Contraseña") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                message?.let { Text(it, color = GymTheme.extended.warning) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    message = when (val r = container.auth.upgradeAnonymous(email, password)) {
                        is AuthOutcome.Error -> r.messageEs
                        else -> "Te enviamos un correo: abre el enlace para confirmarlo."
                    }
                    busy = false
                }
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Cerrar") } },
    )
}
