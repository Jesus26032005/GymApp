package com.gymapp.core.data.auth

import kotlinx.serialization.json.put
import kotlinx.serialization.json.buildJsonObject
import io.ktor.http.isSuccess
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom

sealed interface AuthState {
    /** Supabase sin configurar: la app funciona solo en local. */
    data object Unavailable : AuthState
    data object Loading : AuthState
    data object SignedOut : AuthState
    data class SignedIn(val userId: String, val email: String?, val isAnonymous: Boolean) : AuthState
}

sealed interface AuthOutcome {
    data object Success : AuthOutcome
    /** Supabase envió un correo de confirmación; hay que abrir el enlace y luego entrar. */
    data object CheckEmail : AuthOutcome
    data class Error(val messageEs: String) : AuthOutcome
}

/**
 * Inicio de sesión con Supabase Auth (PLAN.md Fase 1): correo y contraseña, Google (token de
 * Credential Manager) y anónimo. Las cuentas anónimas pueden pasar a permanentes con un correo
 * sin cambiar de id, así que sus datos se conservan.
 */
class AuthRepository(
    private val supabase: SupabaseClient?,
    private val onSignedIn: () -> Unit,
    private val wipeLocalData: suspend () -> Unit,
) {
    val isAvailable: Boolean get() = supabase != null

    val state: Flow<AuthState> = supabase?.auth?.sessionStatus?.map { status ->
        when (status) {
            is SessionStatus.Authenticated -> status.session.user?.toState() ?: AuthState.SignedOut
            is SessionStatus.NotAuthenticated -> AuthState.SignedOut
            is SessionStatus.Initializing -> AuthState.Loading
            // Sin red para renovar el token: la sesión local sigue valiendo para usar la app
            else -> supabase.auth.currentUserOrNull()?.toState() ?: AuthState.Loading
        }
    } ?: flowOf(AuthState.Unavailable)

    suspend fun signInWithEmail(email: String, password: String): AuthOutcome = attempt {
        AuthValidation.check(email, password)?.let { return it }
        client().auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
        AuthOutcome.Success
    }

    suspend fun signUpWithEmail(email: String, password: String): AuthOutcome = attempt {
        AuthValidation.check(email, password)?.let { return it }
        client().auth.signUpWith(Email) {
            this.email = email.trim()
            this.password = password
        }
        // Con confirmación de correo activada (por defecto en Supabase) aún no hay sesión
        if (client().auth.currentSessionOrNull() == null) AuthOutcome.CheckEmail else AuthOutcome.Success
    }

    suspend fun signInAnonymously(): AuthOutcome = attempt {
        client().auth.signInAnonymously()
        AuthOutcome.Success
    }

    /** [idToken] de Credential Manager; [rawNonce] es el nonce sin hashear (a Google se le pasa su SHA-256). */
    suspend fun signInWithGoogle(idToken: String, rawNonce: String): AuthOutcome = attempt {
        client().auth.signInWith(IDToken) {
            this.idToken = idToken
            provider = Google
            nonce = rawNonce
        }
        AuthOutcome.Success
    }

    /** Convierte la cuenta anónima en permanente: mismo usuario, mismos datos. */
    suspend fun upgradeAnonymous(email: String, password: String): AuthOutcome = attempt {
        AuthValidation.check(email, password)?.let { return it }
        client().auth.updateUser {
            this.email = email.trim()
            this.password = password
        }
        AuthOutcome.CheckEmail
    }

    /**
     * Cierra la sesión y borra los datos locales (el móvil puede ser compartido). Lo ya
     * sincronizado sigue en la cuenta; lo pendiente de subir se pierde, por eso la UI avisa antes.
     */
    suspend fun signOut() {
        val auth = supabase?.auth ?: return
        try {
            auth.signOut()
        } catch (e: Exception) {
            auth.clearSession() // sin red: se cierra igualmente en el móvil
        }
        wipeLocalData()
    }

    /**
     * Borra la cuenta y todo lo guardado en el servidor (Edge Function delete-account) y después
     * todo lo local. Necesita red: sin ella no se toca nada y se puede reintentar.
     */
    suspend fun deleteAccount(): AuthOutcome {
        val client = supabase ?: return AuthOutcome.Error("No hay servidor configurado")
        return try {
            val response = client.functions.invoke(
                function = DELETE_ACCOUNT_FUNCTION,
                body = buildJsonObject { put("confirm", DELETE_CONFIRMATION) },
            )
            if (!response.status.isSuccess()) {
                AuthOutcome.Error("El servidor no pudo borrar la cuenta (${response.status.value}). Inténtalo de nuevo.")
            } else {
                client.auth.clearSession() // la cuenta ya no existe: no hay sesión que cerrar en el servidor
                wipeLocalData()
                AuthOutcome.Success
            }
        } catch (e: Exception) {
            AuthOutcome.Error(AuthErrors.messageFor(e))
        }
    }

    private fun client(): SupabaseClient = checkNotNull(supabase) { "Supabase no está configurado" }

    private inline fun attempt(block: () -> AuthOutcome): AuthOutcome = try {
        block().also { if (it == AuthOutcome.Success) onSignedIn() }
    } catch (e: Exception) {
        AuthOutcome.Error(AuthErrors.messageFor(e))
    }

    private fun UserInfo.toState() = AuthState.SignedIn(
        userId = id,
        email = email,
        // Las cuentas anónimas no tienen correo ni teléfono
        isAnonymous = email.isNullOrBlank() && phone.isNullOrBlank(),
    )
}

object AuthValidation {
    const val MIN_PASSWORD = 8
    private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

    fun check(email: String, password: String): AuthOutcome.Error? = when {
        !EMAIL.matches(email.trim()) -> AuthOutcome.Error("Escribe un correo válido.")
        password.length < MIN_PASSWORD -> AuthOutcome.Error("La contraseña necesita al menos $MIN_PASSWORD caracteres.")
        else -> null
    }
}

/** Traduce los errores habituales de Supabase Auth a mensajes para el usuario. */
object AuthErrors {
    fun messageFor(e: Throwable): String {
        val text = (e.message ?: "").lowercase()
        return when {
            "invalid login credentials" in text || "invalid_credentials" in text -> "Correo o contraseña incorrectos."
            "email not confirmed" in text || "email_not_confirmed" in text -> "Confirma tu correo con el enlace que te enviamos y vuelve a entrar."
            "already registered" in text || "user_already_exists" in text || "email_exists" in text -> "Ya existe una cuenta con ese correo. Prueba a entrar."
            "anonymous sign-ins are disabled" in text || "anonymous_provider_disabled" in text -> "El acceso sin cuenta no está activado en el servidor."
            "rate limit" in text || "over_email_send_rate_limit" in text || "429" in text -> "Demasiados intentos. Espera un momento."
            "weak" in text && "password" in text -> "La contraseña es demasiado débil."
            "unable to resolve host" in text || "timeout" in text || "failed to connect" in text || "network" in text ->
                "Sin conexión. Inténtalo cuando tengas internet."
            else -> "No se pudo completar. Inténtalo de nuevo."
        }
    }
}

/** Nonce para Sign in with Google: a Google va el SHA-256 en hexadecimal; a Supabase, el original. */
object Nonce {
    private val random = SecureRandom()

    fun generate(bytes: Int = 32): String {
        val buffer = ByteArray(bytes).also(random::nextBytes)
        return buffer.joinToString("") { "%02x".format(it) }
    }

    fun sha256Hex(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
}

/** Texto que la persona escribe para confirmar; la función lo exige para evitar borrados por error. */
const val DELETE_CONFIRMATION = "BORRAR"
private const val DELETE_ACCOUNT_FUNCTION = "delete-account"
