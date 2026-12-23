package com.gymapp.core.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.gymapp.core.engine.readiness.RecoveryInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.reflect.KClass

enum class HealthAvailability { AVAILABLE, NEEDS_UPDATE, UNAVAILABLE }

/**
 * Lee de Health Connect el sueño de anoche, la VFC (RMSSD) y el pulso en reposo de las últimas
 * 4 semanas, y los resume para el Readiness Score. Solo lectura y solo esos tres tipos: los datos
 * crudos no se guardan ni salen del móvil (se guarda la puntuación del día en el entreno).
 */
class HealthConnectSource(
    private val context: Context,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val clock: () -> Instant = Instant::now,
) {
    val readPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class),
        HealthPermission.getReadPermission(RestingHeartRateRecord::class),
    )

    fun availability(): HealthAvailability = when (HealthConnectClient.getSdkStatus(context)) {
        HealthConnectClient.SDK_AVAILABLE -> HealthAvailability.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthAvailability.NEEDS_UPDATE
        else -> HealthAvailability.UNAVAILABLE
    }

    private val client: HealthConnectClient? by lazy {
        if (availability() == HealthAvailability.AVAILABLE) HealthConnectClient.getOrCreate(context) else null
    }

    private val prefs = context.applicationContext.getSharedPreferences("gymapp_health", Context.MODE_PRIVATE)

    /** Permisos de lectura concedidos (vacío si Health Connect no está o se pidió desconectar). */
    suspend fun granted(): Set<String> {
        if (prefs.getBoolean(KEY_REVOKED, false)) return emptySet()
        return client?.permissionController?.getGrantedPermissions()?.intersect(readPermissions).orEmpty()
    }

    /**
     * Retira todos los permisos de GymApp en Health Connect. Android los quita del todo al reiniciar
     * la app; hasta entonces se tratan como retirados y no se lee nada.
     */
    suspend fun disconnect() {
        prefs.edit().putBoolean(KEY_REVOKED, true).apply()
        client?.permissionController?.revokeAllPermissions()
    }

    /** Antes de pedir permisos otra vez: la persona quiere volver a conectar. */
    fun connectRequested() {
        prefs.edit().remove(KEY_REVOKED).apply()
    }

    suspend fun readRecovery(): RecoveryInput? = withContext(Dispatchers.IO) {
        val c = client ?: return@withContext null
        val granted = granted()
        if (granted.isEmpty()) return@withContext null
        val now = clock()
        val zone = zone()
        val today = now.atZone(zone).toLocalDate()

        val sleep = if (HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) {
            lastNightSleepMinutes(read(c, SleepSessionRecord::class, now.minus(Duration.ofHours(36)), now), today, zone)
        } else null

        val since = today.minusDays(BASELINE_DAYS.toLong()).atStartOfDay(zone).toInstant()
        val hrv = if (HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class) in granted) {
            daily(read(c, HeartRateVariabilityRmssdRecord::class, since, now).map { it.time to it.heartRateVariabilityMillis }, zone)
        } else emptyMap()
        val rhr = if (HealthPermission.getReadPermission(RestingHeartRateRecord::class) in granted) {
            daily(read(c, RestingHeartRateRecord::class, since, now).map { it.time to it.beatsPerMinute.toDouble() }, zone)
        } else emptyMap()

        RecoveryInput(
            sleepMinutes = sleep,
            hrvMs = hrv[today],
            hrvHistoryMs = hrv.filterKeys { it < today }.values.toList(),
            restingHr = rhr[today],
            restingHrHistory = rhr.filterKeys { it < today }.values.toList(),
        )
    }

    private suspend fun <T : Record> read(c: HealthConnectClient, type: KClass<T>, from: Instant, to: Instant): List<T> =
        try {
            c.readRecords(ReadRecordsRequest(type, TimeRangeFilter.between(from, to), pageSize = 1000)).records
        } catch (e: SecurityException) {
            emptyList() // permiso retirado entre medias
        }

    companion object {
        const val BASELINE_DAYS = 28
        private const val KEY_REVOKED = "revoked"
        private val AWAKE = setOf(
            SleepSessionRecord.STAGE_TYPE_AWAKE,
            SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED,
            SleepSessionRecord.STAGE_TYPE_OUT_OF_BED,
        )

        /** Sueño que terminó desde ayer a las 18:00 (la noche pasada y alguna siesta), sin las fases despierto. */
        fun lastNightSleepMinutes(sessions: List<SleepSessionRecord>, today: LocalDate, zone: ZoneId): Int? {
            val from = today.minusDays(1).atTime(18, 0).atZone(zone).toInstant()
            val night = sessions.filter { it.endTime > from }
            if (night.isEmpty()) return null
            val minutes = night.sumOf { s ->
                val total = Duration.between(s.startTime, s.endTime).toMinutes()
                val awake = s.stages.filter { it.stage in AWAKE }.sumOf { Duration.between(it.startTime, it.endTime).toMinutes() }
                (total - awake).coerceAtLeast(0)
            }
            return minutes.toInt().takeIf { it > 0 }
        }

        /** Media por día local. */
        fun daily(values: List<Pair<Instant, Double>>, zone: ZoneId): Map<LocalDate, Double> =
            values.groupBy({ it.first.atZone(zone).toLocalDate() }, { it.second }).mapValues { (_, v) -> v.average() }
    }
}
