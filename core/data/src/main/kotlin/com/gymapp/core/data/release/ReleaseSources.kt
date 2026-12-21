package com.gymapp.core.data.release

import com.gymapp.core.updater.ReleaseInfo
import com.gymapp.core.updater.ReleaseSource
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

/** Fila de `app_release` (mismos nombres de columna en el JSON de prueba). */
object ReleaseMapper {
    fun fromJson(row: JsonObject): ReleaseInfo? {
        fun text(key: String) = (row[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
        fun number(key: String) = (row[key] as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull
        return ReleaseInfo(
            versionCode = number("version_code") ?: return null,
            versionName = text("version_name") ?: return null,
            minSupportedCode = number("min_supported_code") ?: return null,
            apkUrl = text("apk_url") ?: return null,
            sha256 = text("sha256") ?: return null,
            changelogEs = text("changelog_es"),
        )
    }
}

/** Producción: la fila más reciente de `app_release` (lectura pública por RLS, escritura solo desde el pipeline). */
class SupabaseReleaseSource(private val client: SupabaseClient) : ReleaseSource {
    override suspend fun latest(): ReleaseInfo? =
        client.from("app_release").select {
            order("version_code", Order.DESCENDING)
            limit(1)
        }.decodeList<JsonObject>().firstOrNull()?.let(ReleaseMapper::fromJson)
}

/** Pruebas en local (updater.manifestUrl en local.properties): un JSON con las columnas de `app_release`. */
class JsonManifestReleaseSource(private val url: String) : ReleaseSource {
    override suspend fun latest(): ReleaseInfo? = withContext(Dispatchers.IO) {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        try {
            if (connection.responseCode != 200) return@withContext null
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            ReleaseMapper.fromJson(Json.parseToJsonElement(text).jsonObject)
        } finally {
            connection.disconnect()
        }
    }
}
