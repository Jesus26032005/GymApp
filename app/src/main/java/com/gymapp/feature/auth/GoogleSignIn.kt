package com.gymapp.feature.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.gymapp.BuildConfig
import com.gymapp.core.data.auth.AuthOutcome
import com.gymapp.core.data.auth.AuthRepository
import com.gymapp.core.data.auth.Nonce

/**
 * "Continuar con Google" con Credential Manager (sin SDKs de pago). Google devuelve un ID token
 * que Supabase valida; el nonce evita que un token interceptado se reutilice.
 */
object GoogleSignIn {
    val isConfigured: Boolean get() = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()

    /** [activityContext] debe ser una Activity: Credential Manager muestra su hoja encima. */
    suspend fun signIn(activityContext: Context, auth: AuthRepository): AuthOutcome? {
        val rawNonce = Nonce.generate()
        val option = GetGoogleIdOption.Builder()
            .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .setFilterByAuthorizedAccounts(false)
            .setNonce(Nonce.sha256Hex(rawNonce))
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            val credential = CredentialManager.create(activityContext).getCredential(activityContext, request).credential
            if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                auth.signInWithGoogle(GoogleIdTokenCredential.createFrom(credential.data).idToken, rawNonce)
            } else {
                AuthOutcome.Error("Google devolvió una credencial inesperada.")
            }
        } catch (e: GetCredentialCancellationException) {
            null // el usuario cerró la hoja: no es un error
        } catch (e: NoCredentialException) {
            AuthOutcome.Error("No hay ninguna cuenta de Google en este móvil.")
        } catch (e: GetCredentialException) {
            AuthOutcome.Error("No se pudo iniciar sesión con Google.")
        }
    }

    /** Al cerrar sesión, para que la próxima vez se pueda elegir otra cuenta. */
    suspend fun clear(context: Context) {
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {
            // No hay estado que limpiar
        }
    }
}
