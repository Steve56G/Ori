package com.ori.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.oriDataStore: DataStore<Preferences> by preferencesDataStore(name = "ori_preferences")

data class HomeNetworkConfig(
    val ssid: String? = null,
    val bssids: Set<String> = emptySet()
) {
    val isConfigured: Boolean
        get() = !ssid.isNullOrBlank()
}

data class PersistedPresencePrefs(
    val homeNetwork: HomeNetworkConfig = HomeNetworkConfig(),
    val cooldownMinutes: Long = DEFAULT_COOLDOWN_MINUTES,
    val lastReturnTriggerMillis: Long = 0L,
    val lastKnownAtHome: Boolean = false,
    val deviceOwnerMemberId: Long? = null
) {
    companion object {
        const val DEFAULT_COOLDOWN_MINUTES = 30L
    }
}

class OriPreferencesStore(private val context: Context) {

    private object Keys {
        val HOME_SSID = stringPreferencesKey("home_ssid")
        val HOME_BSSIDS = stringSetPreferencesKey("home_bssids")
        val COOLDOWN_MINUTES = longPreferencesKey("cooldown_minutes")
        val LAST_RETURN_TRIGGER_MILLIS = longPreferencesKey("last_return_trigger_millis")
        val LAST_KNOWN_AT_HOME = booleanPreferencesKey("last_known_at_home")
        val DEVICE_OWNER_MEMBER_ID = longPreferencesKey("device_owner_member_id")
    }

    val presencePrefs: Flow<PersistedPresencePrefs> = context.oriDataStore.data.map { prefs ->
        PersistedPresencePrefs(
            homeNetwork = HomeNetworkConfig(
                ssid = prefs[Keys.HOME_SSID],
                bssids = prefs[Keys.HOME_BSSIDS].orEmpty()
            ),
            cooldownMinutes = prefs[Keys.COOLDOWN_MINUTES] ?: PersistedPresencePrefs.DEFAULT_COOLDOWN_MINUTES,
            lastReturnTriggerMillis = prefs[Keys.LAST_RETURN_TRIGGER_MILLIS] ?: 0L,
            lastKnownAtHome = prefs[Keys.LAST_KNOWN_AT_HOME] ?: false,
            deviceOwnerMemberId = prefs[Keys.DEVICE_OWNER_MEMBER_ID]
        )
    }

    suspend fun getSnapshot(): PersistedPresencePrefs = presencePrefs.first()

    suspend fun saveHomeWifi(ssid: String, bssid: String?) {
        val normalizedSsid = ssid.trim()
        val normalizedBssid = bssid?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        context.oriDataStore.edit { prefs ->
            prefs[Keys.HOME_SSID] = normalizedSsid
            prefs[Keys.HOME_BSSIDS] = if (normalizedBssid != null) {
                setOf(normalizedBssid)
            } else {
                emptySet()
            }
            prefs[Keys.LAST_KNOWN_AT_HOME] = true
        }
    }

    suspend fun addMeshBssid(bssid: String) {
        val normalized = bssid.trim().lowercase()
        if (normalized.isEmpty()) return
        context.oriDataStore.edit { prefs ->
            val current = prefs[Keys.HOME_BSSIDS].orEmpty()
            prefs[Keys.HOME_BSSIDS] = current + normalized
        }
    }

    suspend fun clearHomeWifi() {
        context.oriDataStore.edit { prefs ->
            prefs.remove(Keys.HOME_SSID)
            prefs.remove(Keys.HOME_BSSIDS)
            prefs[Keys.LAST_KNOWN_AT_HOME] = false
        }
    }

    suspend fun setCooldownMinutes(minutes: Long) {
        context.oriDataStore.edit { prefs ->
            prefs[Keys.COOLDOWN_MINUTES] = minutes.coerceAtLeast(0L)
        }
    }

    suspend fun recordReturnHomeTrigger(timestampMillis: Long) {
        context.oriDataStore.edit { prefs ->
            prefs[Keys.LAST_RETURN_TRIGGER_MILLIS] = timestampMillis
            prefs[Keys.LAST_KNOWN_AT_HOME] = true
        }
    }

    suspend fun updateLastKnownAtHome(atHome: Boolean) {
        context.oriDataStore.edit { prefs ->
            prefs[Keys.LAST_KNOWN_AT_HOME] = atHome
        }
    }

    suspend fun resetCooldown() {
        context.oriDataStore.edit { prefs ->
            prefs[Keys.LAST_RETURN_TRIGGER_MILLIS] = 0L
        }
    }

    suspend fun setDeviceOwnerMemberIdIfUnset(memberId: Long) {
        context.oriDataStore.edit { prefs ->
            if (prefs[Keys.DEVICE_OWNER_MEMBER_ID] == null) {
                prefs[Keys.DEVICE_OWNER_MEMBER_ID] = memberId
            }
        }
    }

    suspend fun setDeviceOwnerMemberId(memberId: Long) {
        context.oriDataStore.edit { prefs ->
            prefs[Keys.DEVICE_OWNER_MEMBER_ID] = memberId
        }
    }
}
