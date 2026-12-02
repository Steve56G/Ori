package com.ori.app

import android.content.Context
import com.ori.app.data.local.OriDatabase
import com.ori.app.data.preferences.OriPreferencesStore
import com.ori.app.data.repository.HomeRepository
import com.ori.app.domain.wifi.ReturnHomeCoordinator
import com.ori.app.domain.wifi.WifiPresenceManager
import com.ori.app.voice.OriNotificationHelper
import com.ori.app.voice.OriVoiceBriefing

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: OriDatabase = OriDatabase.getInstance(appContext)
    val preferencesStore: OriPreferencesStore = OriPreferencesStore(appContext)
    val repository: HomeRepository = HomeRepository(
        memberDao = database.houseMemberDao(),
        reminderDao = database.homeReminderDao(),
        preferencesStore = preferencesStore
    )
    val notificationHelper: OriNotificationHelper = OriNotificationHelper(appContext)
    val voiceBriefing: OriVoiceBriefing = OriVoiceBriefing(
        context = appContext,
        notificationHelper = notificationHelper
    )
    val returnHomeCoordinator: ReturnHomeCoordinator = ReturnHomeCoordinator(
        repository = repository,
        preferencesStore = preferencesStore,
        voiceBriefing = voiceBriefing
    )
    val wifiPresenceManager: WifiPresenceManager = WifiPresenceManager(
        context = appContext,
        preferencesStore = preferencesStore,
        returnHomeCoordinator = returnHomeCoordinator
    )
}
