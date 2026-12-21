package com.gymapp.feature.session

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.gymapp.MainActivity
import com.gymapp.R

/**
 * Aviso de fin de descanso. Con la app en pantalla, la cuenta atrás de la sesión vibra al llegar a cero;
 * con la app en segundo plano, una alarma muestra una notificación que vibra.
 * Sin permiso de alarmas exactas se usa una ventana de 5 s (suficiente para un descanso).
 */
object RestAlarm {
    private const val CHANNEL = "rest_timer"
    private const val NOTIFICATION_ID = 4201
    private const val EXTRA_TITLE = "title"

    /** La actividad lo actualiza en onStart/onStop. */
    @Volatile var appVisible: Boolean = false

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, "Fin del descanso", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Avisa cuando termina el descanso entre series"
            enableVibration(true)
            vibrationPattern = PATTERN
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Sin este permiso Android retrasa el aviso hasta un par de minutos. */
    fun exactAllowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    /** Abre el ajuste del sistema para permitir alarmas exactas a GymApp. */
    fun requestExact(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val intent = android.content.Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:${context.packageName}"))
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun schedule(context: Context, triggerAtMillis: Long, title: String) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pending = pendingIntent(context, title)
        if (exactAllowed(context)) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        } else {
            alarms.setWindow(AlarmManager.RTC_WAKEUP, triggerAtMillis, 5_000, pending)
        }
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(pendingIntent(context, ""))
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun vibrate(context: Context) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }
        vibrator?.vibrate(VibrationEffect.createWaveform(PATTERN, -1))
    }

    private val PATTERN = longArrayOf(0, 250, 150, 250)

    private fun pendingIntent(context: Context, title: String): PendingIntent =
        PendingIntent.getBroadcast(
            context, 0,
            Intent(context, RestAlarmReceiver::class.java).putExtra(EXTRA_TITLE, title),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    internal fun notify(context: Context, title: String) {
        if (appVisible) return // la pantalla de sesión ya avisa
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            vibrate(context)
            return
        }
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("¡Descanso terminado!")
            .setContentText(title.ifBlank { "Siguiente serie" })
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVibrate(PATTERN)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    internal fun titleOf(intent: Intent): String = intent.getStringExtra(EXTRA_TITLE).orEmpty()
}

class RestAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        RestAlarm.notify(context, RestAlarm.titleOf(intent))
    }
}
