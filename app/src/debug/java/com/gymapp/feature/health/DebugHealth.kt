package com.gymapp.feature.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.metadata.Metadata
import java.time.LocalDate
import java.time.ZoneId

/** Datos de prueba para el emulador: 2 semanas normales y una noche mala hoy. Solo en debug. */
object DebugHealth {
    const val available = true

    val writePermissions: Set<String> = setOf(
        HealthPermission.getWritePermission(SleepSessionRecord::class),
        HealthPermission.getWritePermission(HeartRateVariabilityRmssdRecord::class),
        HealthPermission.getWritePermission(RestingHeartRateRecord::class),
    )

    suspend fun seed(context: Context) {
        val client = HealthConnectClient.getOrCreate(context)
        if (!client.permissionController.getGrantedPermissions().containsAll(writePermissions)) return
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val records = buildList {
            (1..14).forEach { d ->
                val morning = today.minusDays(d.toLong()).atTime(7, 0).atZone(zone)
                add(HeartRateVariabilityRmssdRecord(morning.toInstant(), morning.offset, if (d % 2 == 0) 58.0 else 66.0, Metadata.manualEntry()))
                add(RestingHeartRateRecord(morning.toInstant(), morning.offset, 57L + d % 3, Metadata.manualEntry()))
            }
            val wake = today.atTime(6, 30).atZone(zone)
            val bed = wake.minusHours(5).minusMinutes(10)
            add(SleepSessionRecord(bed.toInstant(), bed.offset, wake.toInstant(), wake.offset, Metadata.manualEntry()))
            add(HeartRateVariabilityRmssdRecord(wake.toInstant(), wake.offset, 41.0, Metadata.manualEntry()))
            add(RestingHeartRateRecord(wake.toInstant(), wake.offset, 65L, Metadata.manualEntry()))
        }
        client.insertRecords(records)
    }
}
