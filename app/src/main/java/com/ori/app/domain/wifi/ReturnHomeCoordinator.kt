package com.ori.app.domain.wifi

import com.ori.app.data.preferences.OriPreferencesStore
import com.ori.app.data.repository.HomeRepository
import com.ori.app.voice.BriefingOutcome
import com.ori.app.voice.OriVoiceBriefing
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class ReturnTriggerSource {
    WIFI_TRANSITION,
    BACKGROUND_WORKER,
    MANUAL_SIMULATION
}

data class ReturnTriggerEvent(
    val memberName: String,
    val reminderCount: Int,
    val source: ReturnTriggerSource,
    val outcome: BriefingOutcome,
    val timestampMillis: Long
)

class ReturnHomeCoordinator(
    private val repository: HomeRepository,
    private val preferencesStore: OriPreferencesStore,
    private val voiceBriefing: OriVoiceBriefing
) {
    private val triggerMutex = Mutex()

    private val _lastEvent = MutableStateFlow<ReturnTriggerEvent?>(null)
    val lastEvent: StateFlow<ReturnTriggerEvent?> = _lastEvent.asStateFlow()

    suspend fun handleReturnHome(
        source: ReturnTriggerSource,
        recordRealTriggerTimestamp: Boolean
    ): ReturnTriggerEvent? = triggerMutex.withLock {
        repository.ensureSeeded()
        val now = System.currentTimeMillis()
        val (member, pendingReminders) = repository.getPendingReturnRemindersForCurrentUser()
        val activeMember = member ?: return null

        if (recordRealTriggerTimestamp) {
            preferencesStore.recordReturnHomeTrigger(now)
            repository.reportPresence(activeMember.id, isAtHome = true, timestampMillis = now)
        }

        val outcome = voiceBriefing.speakReturnHomeBriefing(
            memberName = activeMember.nome,
            reminders = pendingReminders
        )

        val event = ReturnTriggerEvent(
            memberName = activeMember.nome,
            reminderCount = pendingReminders.size,
            source = source,
            outcome = outcome,
            timestampMillis = now
        )
        _lastEvent.value = event
        return event
    }
}
