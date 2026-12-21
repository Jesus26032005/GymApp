package com.gymapp.core.updater

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class UpdateException(message: String) : IOException(message)

/**
 * Descarga el APK en almacenamiento privado de la app calculando su SHA-256 a la vez.
 * Si el hash no coincide, el archivo se borra: nunca se instala un APK sin verificar.
 * HttpURLConnection sigue redirecciones (GitHub redirige a su CDN) pero no de https a http.
 */
class ApkDownloader(
    private val maxBytes: Long = 200L * 1024 * 1024,
    private val open: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
) {
    suspend fun download(release: ReleaseInfo, target: File, onProgress: (Float?) -> Unit = {}): File = withContext(Dispatchers.IO) {
        target.parentFile?.mkdirs()
        val partial = File(target.path + ".part")
        val connection = open(URL(release.apkUrl)).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw UpdateException("El servidor respondió $code")
            val length = connection.contentLengthLong
            if (length > maxBytes) throw UpdateException("El archivo es demasiado grande")
            val digest = MessageDigest.getInstance("SHA-256")
            var read = 0L
            var reported = -1
            connection.inputStream.use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        read += n
                        if (read > maxBytes) throw UpdateException("El archivo es demasiado grande")
                        digest.update(buffer, 0, n)
                        output.write(buffer, 0, n)
                        // Como mucho 100 avisos de progreso
                        val percent = if (length > 0) (read * 100 / length).toInt() else -1
                        if (percent != reported || length <= 0) {
                            reported = percent
                            onProgress(if (length > 0) read.toFloat() / length else null)
                        }
                    }
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (actual != release.sha256) throw UpdateException("El archivo descargado no coincide con el publicado (SHA-256)")
            if (target.exists()) target.delete()
            if (!partial.renameTo(target)) throw UpdateException("No se pudo guardar el archivo")
            target
        } catch (e: Throwable) {
            partial.delete()
            throw e
        } finally {
            connection.disconnect()
        }
    }
}
