package com.gymapp.core.updater

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Actualizador de la distribución propia: consulta la última versión, la descarga, verifica
 * SHA-256, paquete, versión y firma, y la instala con PackageInstaller.
 * Sin [source] (sin servidor configurado) está desactivado y no hace nada.
 */
class Updater(
    context: Context,
    private val source: ReleaseSource?,
    private val scope: CoroutineScope,
    /** Solo en depuración: acepta http a 10.0.2.2/localhost para probar con un servidor local. */
    private val allowLocalHttp: Boolean = false,
    /** Icono monocromo de la app para la notificación de versión nueva. */
    val notificationIcon: Int = android.R.drawable.stat_sys_download_done,
    private val downloader: ApkDownloader = ApkDownloader(),
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("updater", Context.MODE_PRIVATE)

    val enabled: Boolean get() = source != null

    private val packageInfo = appContext.packageManager.getPackageInfo(appContext.packageName, 0)
    val currentCode: Long = PackageInfoCompat.getLongVersionCode(packageInfo)
    val currentName: String = packageInfo.versionName ?: currentCode.toString()

    sealed interface State {
        data object Idle : State
        data object Checking : State
        data object UpToDate : State
        data class Available(val release: ReleaseInfo, val mandatory: Boolean) : State
        data class Downloading(val release: ReleaseInfo, val mandatory: Boolean, val progress: Float?) : State
        /** Falta permitir a GymApp instalar apps; tras volver de Ajustes se reintenta. */
        data class NeedsPermission(val release: ReleaseInfo, val mandatory: Boolean) : State
        data class Installing(val release: ReleaseInfo, val mandatory: Boolean) : State
        data class Failed(val release: ReleaseInfo?, val mandatory: Boolean, val message: String) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    /** Si hay que mostrar el diálogo (respeta «Más tarde» durante 24 h salvo si es obligatoria). */
    private val _prompt = MutableStateFlow(false)
    val prompt: StateFlow<Boolean> = _prompt.asStateFlow()

    private var job: Job? = null
    private val updatesDir = File(appContext.cacheDir, "updates")

    init {
        scope.launch {
            ApkInstaller.results.collect { result ->
                val current = _state.value
                val release = (current as? State.Installing)?.release
                val mandatory = (current as? State.Installing)?.mandatory ?: false
                _state.value = when (result) {
                    // Normalmente el proceso muere al reemplazar la app; esto cubre el caso raro en que no
                    InstallResult.Success -> State.Idle
                    is InstallResult.Failure -> State.Failed(release, mandatory, result.message)
                }
            }
        }
        // Borra APKs de versiones ya instaladas
        updatesDir.listFiles()?.forEach { file ->
            val code = file.name.removePrefix("gymapp-").substringBefore(".").toLongOrNull()
            if (code == null || code <= currentCode) file.delete()
        }
    }

    /** Al abrir la app: como mucho una consulta por hora. */
    fun checkIfStale() {
        val last = prefs.getLong(KEY_LAST_CHECK, 0)
        if (System.currentTimeMillis() - last >= CHECK_INTERVAL_MS) check(manual = false)
    }

    fun check(manual: Boolean = true) {
        val source = source ?: return
        if (job?.isActive == true) return
        job = scope.launch {
            _state.value = State.Checking
            val decision = try {
                UpdatePolicy.decide(currentCode, source.latest(), allowLocalHttp)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo consultar la última versión", e)
                _state.value = if (manual) State.Failed(null, false, "Sin conexión con el servidor") else State.Idle
                return@launch
            }
            prefs.edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
            when (decision) {
                UpdateDecision.None -> {
                    _state.value = State.UpToDate
                    _prompt.value = manual
                }
                is UpdateDecision.Available -> {
                    _state.value = State.Available(decision.release, decision.mandatory)
                    _prompt.value = manual || UpdatePolicy.shouldPrompt(
                        decision,
                        dismissedCode = prefs.getLong(KEY_DISMISSED_CODE, -1),
                        dismissedAtMs = prefs.getLong(KEY_DISMISSED_AT, 0),
                        nowMs = System.currentTimeMillis(),
                    )
                }
            }
        }
    }

    /** Consulta sin interfaz (trabajo diario): devuelve la versión si hay una nueva. */
    internal suspend fun latestAvailable(): UpdateDecision.Available? {
        val release = source?.latest() ?: return null
        return UpdatePolicy.decide(currentCode, release, allowLocalHttp) as? UpdateDecision.Available
    }

    fun startUpdate() {
        val (release, mandatory) = when (val s = _state.value) {
            is State.Available -> s.release to s.mandatory
            is State.NeedsPermission -> s.release to s.mandatory
            is State.Failed -> (s.release ?: return) to s.mandatory
            else -> return
        }
        if (job?.isActive == true) return
        job = scope.launch {
            try {
                val target = File(updatesDir, "gymapp-${release.versionCode}.apk")
                val cached = withContext(Dispatchers.IO) { target.exists() && sha256(target) == release.sha256 }
                val apk = if (cached) {
                    target
                } else {
                    _state.value = State.Downloading(release, mandatory, null)
                    downloader.download(release, target) { p -> _state.value = State.Downloading(release, mandatory, p) }
                }
                withContext(Dispatchers.IO) { ApkInstaller.verify(appContext, apk, release.versionCode) }?.let { problem ->
                    apk.delete()
                    throw UpdateException(problem)
                }
                if (!ApkInstaller.canInstall(appContext)) {
                    _state.value = State.NeedsPermission(release, mandatory)
                    return@launch
                }
                _state.value = State.Installing(release, mandatory)
                withContext(Dispatchers.IO) { ApkInstaller.install(appContext, apk) }
            } catch (e: CancellationException) {
                _state.value = State.Available(release, mandatory)
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Actualización fallida", e)
                _state.value = State.Failed(release, mandatory, (e as? UpdateException)?.message ?: "Error de red al descargar")
            }
        }
    }

    /** Intent para dar permiso de instalación; al volver a la app llama a [startUpdate]. */
    fun permissionIntent(): Intent = ApkInstaller.permissionIntent(appContext)

    fun cancel() {
        job?.cancel()
    }

    /** «Más tarde»: no se vuelve a preguntar por esta versión en 24 h. */
    fun dismiss() {
        val s = _state.value
        val release = when (s) {
            is State.Available -> s.release.takeUnless { s.mandatory }
            is State.Failed -> s.release.takeUnless { s.mandatory }
            else -> null
        }
        if (release != null) {
            prefs.edit().putLong(KEY_DISMISSED_CODE, release.versionCode).putLong(KEY_DISMISSED_AT, System.currentTimeMillis()).apply()
        }
        if (s.isMandatory()) return
        _prompt.value = false
        if (s is State.UpToDate || (s is State.Failed && s.release == null)) _state.value = State.Idle
    }

    private fun State.isMandatory() = when (this) {
        is State.Available -> mandatory
        is State.Downloading -> mandatory
        is State.NeedsPermission -> mandatory
        is State.Installing -> mandatory
        is State.Failed -> mandatory
        else -> false
    }

    private fun sha256(file: File): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val TAG = "Updater"
        private const val KEY_LAST_CHECK = "last_check"
        private const val KEY_DISMISSED_CODE = "dismissed_code"
        private const val KEY_DISMISSED_AT = "dismissed_at"
        private const val CHECK_INTERVAL_MS = 60L * 60 * 1000
    }
}

/** La Application lo implementa para que el trabajo diario encuentre el actualizador. */
interface UpdaterOwner {
    val updater: Updater
}
