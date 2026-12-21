package com.gymapp.core.data.sync

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.gymapp.core.data.DataContainerOwner
import java.util.concurrent.TimeUnit

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as DataContainerOwner).dataContainer
        val engine = container.syncEngine ?: return Result.success() // Supabase sin configurar: solo local
        val userId = container.currentUserId() ?: return Result.success() // sin sesión: se sube al iniciarla
        return try {
            container.account.bindTo(userId) // primera vez con esta cuenta: sube también lo creado antes
            if (container.account.measurementsPurgePending) {
                container.remote?.deleteAll(AccountBinding.MEASUREMENTS, userId) // dejó de sincronizar medidas: fuera del servidor
                container.account.markMeasurementsPurged()
            }
            val report = engine.sync(userId)
            container.account.markSynced()
            Log.i(TAG, "Sincronizado: ${report.pushed} subidas, ${report.pulled} descargadas")
            Result.success()
        } catch (e: Exception) {
            Log.w(TAG, "Fallo de sincronización (intento $runAttemptCount)", e)
            if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val TAG = "GymSync"
        private const val MAX_ATTEMPTS = 8
        private const val UNIQUE_NOW = "sync-now"
        private const val UNIQUE_PERIODIC = "sync-periodic"

        private val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        /** Tras cada escritura local. Espera unos segundos para agrupar cambios seguidos (p. ej. varias series). */
        fun requestSoon(context: Context, delaySeconds: Long = 10) {
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(constraints)
                .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_NOW, ExistingWorkPolicy.REPLACE, request)
        }

        /** Descarga periódica (cambios hechos en otro dispositivo). */
        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS).setConstraints(constraints).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(UNIQUE_PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
