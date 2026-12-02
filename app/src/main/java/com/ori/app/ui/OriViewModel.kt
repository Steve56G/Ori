package com.ori.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ori.app.BuildConfig
import com.ori.app.OriApplication
import com.ori.app.data.local.entity.HouseMember
import com.ori.app.data.local.entity.ReminderWithMember
import com.ori.app.domain.reminder.ReminderVisibility
import com.ori.app.domain.wifi.ReturnTriggerEvent
import com.ori.app.domain.wifi.ReturnTriggerSource
import com.ori.app.domain.wifi.WifiPresenceSnapshot
import com.ori.app.voice.BriefingOutcome
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class OriUiState(
    val wifiSnapshot: WifiPresenceSnapshot = WifiPresenceSnapshot(),
    val members: List<HouseMember> = emptyList(),
    val currentUser: HouseMember? = null,
    val deviceOwnerId: Long? = null,
    val reminders: List<ReminderWithMember> = emptyList(),
    val isSpeaking: Boolean = false,
    val lastBriefingText: String? = null,
    val lastDeliveryStatus: String? = null,
    val lastTriggerEvent: ReturnTriggerEvent? = null,
    val selectedMemberFilterId: Long? = null,
    val showCompletedReminders: Boolean = true,
    val isChiefMode: Boolean = false,
    val isRefreshing: Boolean = false
)

private data class VoiceUiSlice(
    val isSpeaking: Boolean,
    val lastBriefingText: String?,
    val lastDeliveryStatus: String?,
    val lastTriggerEvent: ReturnTriggerEvent?
)

private data class ControlUiSlice(
    val selectedMemberFilterId: Long?,
    val showCompleted: Boolean,
    val deviceOwnerId: Long?,
    val isChiefMode: Boolean,
    val isRefreshing: Boolean
)

class OriViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as OriApplication).container
    private val repository = container.repository
    private val preferencesStore = container.preferencesStore
    private val wifiManager = container.wifiPresenceManager
    private val voiceBriefing = container.voiceBriefing
    private val coordinator = container.returnHomeCoordinator

    private val selectedMemberFilterFlow = MutableStateFlow<Long?>(null)
    private val showCompletedFlow = MutableStateFlow(true)
    private val isChiefModeFlow = MutableStateFlow(false)
    private val isRefreshingFlow = MutableStateFlow(false)

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val voiceSlice = combine(
        voiceBriefing.isSpeaking,
        voiceBriefing.lastBriefingText,
        voiceBriefing.lastDeliveryStatus,
        coordinator.lastEvent
    ) { speaking, text, status, event ->
        VoiceUiSlice(
            isSpeaking = speaking,
            lastBriefingText = text,
            lastDeliveryStatus = status,
            lastTriggerEvent = event
        )
    }

    private val controlSlice = combine(
        selectedMemberFilterFlow,
        showCompletedFlow,
        preferencesStore.presencePrefs.map { it.deviceOwnerMemberId }.distinctUntilChanged(),
        isChiefModeFlow,
        isRefreshingFlow
    ) { memberFilter, showCompleted, ownerId, chiefMode, refreshing ->
        ControlUiSlice(
            selectedMemberFilterId = memberFilter,
            showCompleted = showCompleted,
            deviceOwnerId = ownerId,
            isChiefMode = BuildConfig.DEBUG && chiefMode,
            isRefreshing = refreshing
        )
    }

    val uiState: StateFlow<OriUiState> = combine(
        wifiManager.snapshot,
        repository.members,
        repository.currentUser,
        repository.remindersWithMembers,
        voiceSlice,
        controlSlice
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val wifi = values[0] as WifiPresenceSnapshot
        @Suppress("UNCHECKED_CAST")
        val members = values[1] as List<HouseMember>
        val currentUser = values[2] as HouseMember?
        @Suppress("UNCHECKED_CAST")
        val allReminders = values[3] as List<ReminderWithMember>
        val voice = values[4] as VoiceUiSlice
        val controls = values[5] as ControlUiSlice

        val visibleReminders = allReminders.filter { item ->
            ReminderVisibility.canView(
                reminder = item.reminder,
                viewerMemberId = currentUser?.id,
                isChiefMode = controls.isChiefMode
            )
        }

        OriUiState(
            wifiSnapshot = wifi,
            members = members,
            currentUser = currentUser,
            deviceOwnerId = controls.deviceOwnerId,
            reminders = visibleReminders,
            isSpeaking = voice.isSpeaking,
            lastBriefingText = voice.lastBriefingText,
            lastDeliveryStatus = voice.lastDeliveryStatus,
            lastTriggerEvent = voice.lastTriggerEvent,
            selectedMemberFilterId = controls.selectedMemberFilterId,
            showCompletedReminders = controls.showCompleted,
            isChiefMode = controls.isChiefMode,
            isRefreshing = controls.isRefreshing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = OriUiState(wifiSnapshot = wifiManager.snapshot.value)
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
        viewModelScope.launch {
            while (true) {
                delay(15_000L)
                wifiManager.tickCooldownClock()
            }
        }
    }

    fun refreshPermissionsAndWifi() {
        wifiManager.refreshEnvironmentState()
    }

    fun refreshData() {
        if (isRefreshingFlow.value) return
        viewModelScope.launch {
            isRefreshingFlow.value = true
            try {
                wifiManager.refreshEnvironmentState()
                repository.syncPending()
                delay(350L)
            } finally {
                isRefreshingFlow.value = false
            }
        }
    }

    fun saveCurrentWifiAsHome() {
        viewModelScope.launch {
            wifiManager.saveCurrentWifiAsHome()
                .onSuccess { ssid ->
                    _snackbarMessages.tryEmit("Wi-Fi \"$ssid\" impostato come Casa")
                }
                .onFailure { error ->
                    _snackbarMessages.tryEmit(error.message ?: "Impossibile salvare il Wi-Fi")
                }
        }
    }

    fun addCurrentBssidToMesh() {
        viewModelScope.launch {
            wifiManager.addCurrentBssidToMesh()
                .onSuccess { bssid ->
                    _snackbarMessages.tryEmit("Nodo mesh aggiunto ($bssid)")
                }
                .onFailure { error ->
                    _snackbarMessages.tryEmit(error.message ?: "BSSID non disponibile")
                }
        }
    }

    fun clearHomeWifi() {
        viewModelScope.launch {
            wifiManager.clearHomeWifi()
            _snackbarMessages.tryEmit("Wi-Fi di casa rimosso")
        }
    }

    fun setCooldownMinutes(minutes: Long) {
        viewModelScope.launch {
            wifiManager.setCooldownMinutes(minutes)
        }
    }

    fun resetCooldown() {
        viewModelScope.launch {
            wifiManager.resetCooldown()
            _snackbarMessages.tryEmit("Cooldown azzerato")
        }
    }

    fun toggleChiefMode() {
        if (!BuildConfig.DEBUG) return
        val next = !isChiefModeFlow.value
        isChiefModeFlow.value = next
        _snackbarMessages.tryEmit(
            if (next) "Modalità Capo (Debug) attivata" else "Modalità Capo disattivata"
        )
    }

    fun disableChiefMode() {
        if (!isChiefModeFlow.value) return
        isChiefModeFlow.value = false
        _snackbarMessages.tryEmit("Modalità Capo disattivata")
    }

    fun assumeMember(memberId: Long) {
        viewModelScope.launch {
            val chiefActive = BuildConfig.DEBUG && isChiefModeFlow.value
            repository.assumeMember(memberId, isChiefMode = chiefActive)
                .onSuccess { member ->
                    _snackbarMessages.tryEmit("Stai agendo come ${member.nome}")
                }
                .onFailure { error ->
                    _snackbarMessages.tryEmit(error.message ?: "Operazione non consentita")
                }
        }
    }

    fun returnToOwnerProfile() {
        viewModelScope.launch {
            repository.returnToOwnerProfile()
                .onSuccess { owner ->
                    _snackbarMessages.tryEmit("Sei tornato al tuo profilo (${owner.nome})")
                }
                .onFailure { error ->
                    _snackbarMessages.tryEmit(error.message ?: "Profilo titolare non trovato")
                }
        }
    }

    fun addMember(name: String, creatorMemberIdOverride: Long? = null) {
        viewModelScope.launch {
            val allowedOverride = if (BuildConfig.DEBUG && isChiefModeFlow.value) {
                creatorMemberIdOverride
            } else {
                null
            }
            val id = repository.addMember(name, creatorMemberIdOverride = allowedOverride)
            if (id != null) {
                _snackbarMessages.tryEmit("Membro aggiunto alla casa")
            }
        }
    }

    fun deleteMember(memberId: Long) {
        viewModelScope.launch {
            val chiefActive = BuildConfig.DEBUG && isChiefModeFlow.value
            repository.deleteMember(memberId, isChiefMode = chiefActive)
                .onSuccess { deletedName ->
                    if (selectedMemberFilterFlow.value == memberId) {
                        selectedMemberFilterFlow.value = null
                    }
                    _snackbarMessages.tryEmit("Membro \"$deletedName\" eliminato")
                }
                .onFailure { error ->
                    _snackbarMessages.tryEmit(error.message ?: "Impossibile eliminare il membro")
                }
        }
    }

    fun addReminder(
        title: String,
        assignedToMemberId: Long,
        triggerOnReturnHome: Boolean,
        privato: Boolean
    ) {
        viewModelScope.launch {
            val id = repository.addReminder(
                title = title,
                assignedToMemberId = assignedToMemberId,
                triggerOnReturnHome = triggerOnReturnHome,
                privato = privato
            )
            if (id != null) {
                _snackbarMessages.tryEmit("Promemoria salvato")
            }
        }
    }

    fun toggleReminderCompleted(reminderId: Long, completed: Boolean) {
        viewModelScope.launch {
            repository.toggleReminderCompleted(reminderId, completed)
        }
    }

    fun deleteReminder(reminderId: Long) {
        viewModelScope.launch {
            repository.deleteReminder(reminderId)
        }
    }

    fun setMemberFilter(memberId: Long?) {
        selectedMemberFilterFlow.value = memberId
    }

    fun setShowCompletedReminders(show: Boolean) {
        showCompletedFlow.value = show
    }

    fun simulateReturnHome() {
        viewModelScope.launch {
            val event = coordinator.handleReturnHome(
                source = ReturnTriggerSource.MANUAL_SIMULATION,
                recordRealTriggerTimestamp = false
            )
            if (event == null) {
                _snackbarMessages.tryEmit("Nessun membro selezionato")
                return@launch
            }
            when (val outcome = event.outcome) {
                is BriefingOutcome.NothingToReport -> {
                    _snackbarMessages.tryEmit("Nessun promemoria attivo al rientro per ${event.memberName}")
                }
                is BriefingOutcome.SpokenAndNotified -> {
                    _snackbarMessages.tryEmit("Briefing vocale avviato per ${event.memberName}")
                }
                is BriefingOutcome.NotificationFallback -> {
                    _snackbarMessages.tryEmit("Notifica inviata (${outcome.reason})")
                }
            }
        }
    }

    fun stopSpeaking() {
        voiceBriefing.stopSpeaking()
    }
}
