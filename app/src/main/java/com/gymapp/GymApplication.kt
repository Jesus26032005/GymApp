package com.gymapp

import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import com.gymapp.core.updater.UpdaterOwner
import com.gymapp.core.updater.Updater
import com.gymapp.core.updater.UpdateCheckWorker
import android.app.Application
import com.gymapp.core.data.DataContainer
import com.gymapp.core.data.DataContainerOwner
import com.gymapp.feature.session.RestAlarm

class GymApplication : Application(), DataContainerOwner, UpdaterOwner {
    override val dataContainer: DataContainer by lazy { DataContainer(this) }

    /** Vive lo que el proceso: una descarga sigue aunque se cierre la pantalla. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override val updater: Updater by lazy {
        Updater(
            context = this,
            source = dataContainer.releaseSource,
            scope = appScope,
            allowLocalHttp = BuildConfig.DEBUG,
            notificationIcon = R.drawable.ic_notification,
        )
    }

    override fun onCreate() {
        super.onCreate()
        dataContainer.start()
        RestAlarm.createChannel(this)
        if (updater.enabled) UpdateCheckWorker.schedule(this)
    }
}
