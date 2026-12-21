package com.gymapp

import android.app.Application
import com.gymapp.core.data.DataContainer
import com.gymapp.core.data.DataContainerOwner
import com.gymapp.feature.session.RestAlarm

class GymApplication : Application(), DataContainerOwner {
    override val dataContainer: DataContainer by lazy { DataContainer(this) }

    override fun onCreate() {
        super.onCreate()
        dataContainer.start()
        RestAlarm.createChannel(this)
    }
}
