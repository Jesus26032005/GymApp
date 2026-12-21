package com.gymapp.core.updater

import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlinx.coroutines.runBlocking

class ApkDownloaderTest {
    private val body = ByteArray(300_000) { (it % 251).toByte() }
    private val sha = MessageDigest.getInstance("SHA-256").digest(body).joinToString("") { "%02x".format(it) }
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/app.apk") { ex ->
            ex.sendResponseHeaders(200, body.size.toLong())
            ex.responseBody.use { it.write(body) }
        }
        createContext("/missing.apk") { ex -> ex.sendResponseHeaders(404, -1); ex.close() }
        start()
    }
    private val dir: File = Files.createTempDirectory("updater").toFile()
    private fun url(path: String) = "http://127.0.0.1:${server.address.port}$path"
    private fun release(path: String = "/app.apk", hash: String = sha) = ReleaseInfo(2, "0.2.0", 1, url(path), hash, null)

    @AfterTest
    fun tearDown() {
        server.stop(0)
        dir.deleteRecursively()
    }

    @Test
    fun downloadsAndVerifiesHash() = runBlocking {
        val progress = mutableListOf<Float?>()
        val file = ApkDownloader().download(release(), File(dir, "gymapp-2.apk")) { progress += it }
        assertContentEquals(body, file.readBytes())
        assertEquals(1f, progress.last())
        assertFalse(File(dir, "gymapp-2.apk.part").exists())
    }

    @Test
    fun wrongHashDeletesTheFile() = runBlocking {
        val target = File(dir, "gymapp-2.apk")
        assertFailsWith<UpdateException> { ApkDownloader().download(release(hash = "0".repeat(64)), target) }
        assertFalse(target.exists())
        assertFalse(File(dir, "gymapp-2.apk.part").exists())
    }

    @Test
    fun httpErrorsAndOversizedFilesFail() = runBlocking {
        assertFailsWith<UpdateException> { ApkDownloader().download(release("/missing.apk"), File(dir, "a.apk")) }
        assertFailsWith<UpdateException> { ApkDownloader(maxBytes = 1_000).download(release(), File(dir, "b.apk")) }
        assertFalse(File(dir, "b.apk").exists())
    }
}
