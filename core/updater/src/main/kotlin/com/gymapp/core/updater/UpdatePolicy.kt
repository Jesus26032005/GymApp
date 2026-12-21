package com.gymapp.core.updater

/** Una versión publicada (fila de `app_release` o el JSON equivalente). */
data class ReleaseInfo(
    val versionCode: Long,
    val versionName: String,
    /** Las versiones por debajo de este código deben actualizar para seguir usando la app. */
    val minSupportedCode: Long,
    val apkUrl: String,
    /** SHA-256 del APK en hexadecimal, minúsculas. */
    val sha256: String,
    val changelogEs: String?,
)

/** De dónde se lee la última versión publicada. null = no hay ninguna o no se pudo saber. */
fun interface ReleaseSource {
    suspend fun latest(): ReleaseInfo?
}

sealed interface UpdateDecision {
    data object None : UpdateDecision
    data class Available(val release: ReleaseInfo, val mandatory: Boolean) : UpdateDecision
}

object UpdatePolicy {
    private val SHA256 = Regex("^[0-9a-f]{64}$")
    private val LOCAL_HOSTS = Regex("^http://(10\\.0\\.2\\.2|localhost|127\\.0\\.0\\.1)(:\\d+)?/.*")

    /**
     * Motivos por los que una versión publicada no es aceptable. Vacío = válida.
     * [allowLocalHttp] solo en builds de depuración, para probar contra un servidor en el ordenador.
     */
    fun problems(release: ReleaseInfo, allowLocalHttp: Boolean = false): List<String> = buildList {
        if (release.versionCode <= 0) add("versionCode no positivo")
        if (release.minSupportedCode !in 1..release.versionCode) add("minSupportedCode fuera de 1..versionCode")
        if (release.versionName.isBlank()) add("versionName vacío")
        if (!SHA256.matches(release.sha256)) add("sha256 no es hexadecimal de 64 caracteres en minúsculas")
        val https = release.apkUrl.startsWith("https://") && release.apkUrl.length > "https://".length
        if (!https && !(allowLocalHttp && LOCAL_HOSTS.matches(release.apkUrl))) add("apkUrl debe ser https")
    }

    fun decide(currentCode: Long, release: ReleaseInfo?, allowLocalHttp: Boolean = false): UpdateDecision {
        if (release == null || release.versionCode <= currentCode) return UpdateDecision.None
        if (problems(release, allowLocalHttp).isNotEmpty()) return UpdateDecision.None
        return UpdateDecision.Available(release, mandatory = currentCode < release.minSupportedCode)
    }

    const val REMIND_AFTER_MS = 24L * 60 * 60 * 1000

    /** Tras «Más tarde» no se vuelve a preguntar por esa versión en 24 h; si es obligatoria, siempre. */
    fun shouldPrompt(decision: UpdateDecision.Available, dismissedCode: Long, dismissedAtMs: Long, nowMs: Long): Boolean =
        decision.mandatory || dismissedCode != decision.release.versionCode || nowMs - dismissedAtMs >= REMIND_AFTER_MS
}
