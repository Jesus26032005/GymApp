package com.gymapp.core.updater

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/** Una vez al día, con red: si hay versión nueva, una notificación (una sola vez por versión). */
class UpdateCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val updater = (applicationContext as? UpdaterOwner)?.updater ?: return Result.success()
        val available = runCatching { updater.latestAvailable() }.getOrElse { return Result.retry() } ?: return Result.success()
        val prefs = applicationContext.getSharedPreferences("updater", Context.MODE_PRIVATE)
        if (prefs.getLong(KEY_NOTIFIED, -1) == available.release.versionCode) return Result.success()
        if (notify(applicationContext, available, updater.notificationIcon)) prefs.edit().putLong(KEY_NOTIFIED, available.release.versionCode).apply()
        return Result.success()
    }

    companion object {
        private const val WORK = "update-check"
        private const val CHANNEL = "updates"
        private const val KEY_NOTIFIED = "notified_code"
        private const val NOTIFICATION_ID = 4301

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(1, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        private fun notify(context: Context, available: UpdateDecision.Available, icon: Int): Boolean {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
                android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
            ) return false
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Actualizaciones", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Avisa cuando hay una versión nueva de GymApp"
                },
            )
            val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return false
            val open = PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val release = available.release
            val notification = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(icon)
                .setContentTitle(if (available.mandatory) "Actualiza GymApp para seguir usándola" else "GymApp ${release.versionName} disponible")
                .setContentText(release.changelogEs?.lineSequence()?.firstOrNull { it.isNotBlank() } ?: "Toca para ver las novedades")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            return runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification); true }.getOrDefault(false)
        }
    }
}
