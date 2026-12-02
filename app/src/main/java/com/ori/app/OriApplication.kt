package com.ori.app

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class OriApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationHelper.ensureChannel()
        container.wifiPresenceManager.start()
        appScope.launch {
            container.repository.ensureSeeded()
        }
    }

    override fun onTerminate() {
        container.voiceBriefing.shutdown()
        super.onTerminate()
    }
}
