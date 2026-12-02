package com.ori.app.domain.wifi

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.ori.app.data.preferences.OriPreferencesStore
import com.ori.app.data.preferences.PersistedPresencePrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class WifiPresenceManager(
    private val context: Context,
    private val preferencesStore: OriPreferencesStore,
    private val returnHomeCoordinator: ReturnHomeCoordinator
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private val currentWifiFlow = MutableStateFlow(WifiConnectionInfo())
    private val permissionsFlow = MutableStateFlow(readPermissionAndLocationState())
    private val tickerFlow = MutableStateFlow(System.currentTimeMillis())

    private val _snapshot = MutableStateFlow(
        WifiPresenceSnapshot(permissions = permissionsFlow.value)
    )
    val snapshot: StateFlow<WifiPresenceSnapshot> = _snapshot.asStateFlow()

    private var registeredCallback: ConnectivityManager.NetworkCallback? = null
    private var started = false

    init {
        scope.launch {
            combine(
                currentWifiFlow,
                preferencesStore.presencePrefs,
                permissionsFlow,
                tickerFlow
            ) { wifi, prefs, perms, now ->
                buildSnapshot(wifi, prefs, perms, now)
            }.collect { updated ->
                _snapshot.value = updated
            }
        }
    }

    fun start() {
        if (started) return
        started = true
        refreshEnvironmentState()
        registerWifiCallback()
        schedulePeriodicBackgroundCheck()
    }

    fun refreshEnvironmentState() {
        permissionsFlow.value = readPermissionAndLocationState()
        tickerFlow.value = System.currentTimeMillis()
        readImmediateWifiSnapshot()?.let { currentWifiFlow.value = it }

        // Re-register callback so API 31+ delivers unredacted WifiInfo immediately after permission changes.
        if (started) {
            unregisterWifiCallback()
            registerWifiCallback()
        }
    }

    fun tickCooldownClock() {
        tickerFlow.value = System.currentTimeMillis()
    }

    suspend fun saveCurrentWifiAsHome(): Result<String> {
        refreshEnvironmentState()
        val perms = permissionsFlow.value
        if (!perms.hasFineLocation) {
            return Result.failure(IllegalStateException("Permesso posizione precisa mancante"))
        }
        if (!perms.isSystemLocationEnabled) {
            return Result.failure(IllegalStateException("Localizzazione di sistema disattivata"))
        }

        val wifi = currentWifiFlow.value
        val ssid = WifiEvaluator.normalizeSsid(wifi.ssid)
            ?: return Result.failure(IllegalStateException("Nessuna rete Wi-Fi leggibile connessa"))
        val bssid = WifiEvaluator.normalizeBssid(wifi.bssid)

        preferencesStore.saveHomeWifi(ssid = ssid, bssid = bssid)
        return Result.success(ssid)
    }

    suspend fun addCurrentBssidToMesh(): Result<String> {
        val bssid = WifiEvaluator.normalizeBssid(currentWifiFlow.value.bssid)
            ?: return Result.failure(IllegalStateException("BSSID attuale non disponibile"))
        preferencesStore.addMeshBssid(bssid)
        return Result.success(bssid)
    }

    suspend fun clearHomeWifi() {
        preferencesStore.clearHomeWifi()
    }

    suspend fun setCooldownMinutes(minutes: Long) {
        preferencesStore.setCooldownMinutes(minutes)
        tickerFlow.value = System.currentTimeMillis()
    }

    suspend fun resetCooldown() {
        preferencesStore.resetCooldown()
        tickerFlow.value = System.currentTimeMillis()
    }

    suspend fun evaluateCurrentPresence(source: ReturnTriggerSource) {
        permissionsFlow.value = readPermissionAndLocationState()
        readImmediateWifiSnapshot()?.let { currentWifiFlow.value = it }
        evaluatePresenceFromWifiUpdate(currentWifiFlow.value, source)
    }

    private fun buildSnapshot(
        wifi: WifiConnectionInfo,
        prefs: PersistedPresencePrefs,
        perms: PermissionAndLocationState,
        nowMillis: Long
    ): WifiPresenceSnapshot {
        val match = WifiEvaluator.evaluateHomeMatch(wifi, prefs.homeNetwork)
        val cooldown = WifiEvaluator.evaluateCooldown(
            lastTriggerTimestampMillis = prefs.lastReturnTriggerMillis,
            cooldownMinutes = prefs.cooldownMinutes,
            nowMillis = nowMillis
        )
        return WifiPresenceSnapshot(
            currentWifi = wifi,
            homeConfig = prefs.homeNetwork,
            permissions = perms,
            matchStatus = match,
            cooldownMinutes = prefs.cooldownMinutes,
            cooldownStatus = cooldown,
            lastTriggerTimestampMillis = prefs.lastReturnTriggerMillis
        )
    }

    private fun registerWifiCallback() {
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()

        val callback = createNetworkCallback()
        registeredCallback = callback
        try {
            connectivityManager.registerNetworkCallback(request, callback)
        } catch (_: SecurityException) {
            // Missing network state permission; handled gracefully via state banner.
        }
    }

    private fun unregisterWifiCallback() {
        val existing = registeredCallback ?: return
        runCatching { connectivityManager.unregisterNetworkCallback(existing) }
        registeredCallback = null
    }

    private fun createNetworkCallback(): ConnectivityManager.NetworkCallback {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                override fun onAvailable(network: Network) {
                    val caps = connectivityManager.getNetworkCapabilities(network)
                    handleCapabilitiesUpdate(caps)
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    handleCapabilitiesUpdate(networkCapabilities)
                }

                override fun onLost(network: Network) {
                    handleWifiDisconnected()
                }

                override fun onUnavailable() {
                    handleWifiDisconnected()
                }
            }
        } else {
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    handleLegacyWifiUpdate()
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    handleLegacyWifiUpdate()
                }

                override fun onLost(network: Network) {
                    handleWifiDisconnected()
                }

                override fun onUnavailable() {
                    handleWifiDisconnected()
                }
            }
        }
    }

    private fun handleCapabilitiesUpdate(capabilities: NetworkCapabilities?) {
        val wifiInfo = capabilities?.transportInfo as? WifiInfo
        val info = if (wifiInfo != null) {
            WifiConnectionInfo(
                ssid = WifiEvaluator.normalizeSsid(wifiInfo.ssid),
                bssid = WifiEvaluator.normalizeBssid(wifiInfo.bssid),
                isWifiConnected = true
            )
        } else {
            readLegacyWifiInfoIfConnected() ?: WifiConnectionInfo(isWifiConnected = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true)
        }
        currentWifiFlow.value = info
        scope.launch {
            evaluatePresenceFromWifiUpdate(info, ReturnTriggerSource.WIFI_TRANSITION)
        }
    }

    private fun handleLegacyWifiUpdate() {
        val info = readLegacyWifiInfoIfConnected() ?: WifiConnectionInfo(isWifiConnected = true)
        currentWifiFlow.value = info
        scope.launch {
            evaluatePresenceFromWifiUpdate(info, ReturnTriggerSource.WIFI_TRANSITION)
        }
    }

    private fun handleWifiDisconnected() {
        val info = WifiConnectionInfo(isWifiConnected = false)
        currentWifiFlow.value = info
        scope.launch {
            preferencesStore.updateLastKnownAtHome(false)
            tickerFlow.value = System.currentTimeMillis()
        }
    }

    private suspend fun evaluatePresenceFromWifiUpdate(
        wifi: WifiConnectionInfo,
        source: ReturnTriggerSource
    ) {
        val prefs = preferencesStore.getSnapshot()
        val now = System.currentTimeMillis()
        tickerFlow.value = now

        val matchStatus = WifiEvaluator.evaluateHomeMatch(wifi, prefs.homeNetwork)
        val isAtHomeNow = matchStatus == HomeMatchStatus.AT_HOME_EXACT
        val cooldown = WifiEvaluator.evaluateCooldown(
            lastTriggerTimestampMillis = prefs.lastReturnTriggerMillis,
            cooldownMinutes = prefs.cooldownMinutes,
            nowMillis = now
        )

        if (WifiEvaluator.shouldTriggerReturnHome(prefs.lastKnownAtHome, isAtHomeNow, cooldown)) {
            returnHomeCoordinator.handleReturnHome(
                source = source,
                recordRealTriggerTimestamp = true
            )
        } else if (prefs.lastKnownAtHome != isAtHomeNow) {
            preferencesStore.updateLastKnownAtHome(isAtHomeNow)
        }
    }

    private fun readImmediateWifiSnapshot(): WifiConnectionInfo? {
        val activeNetwork = connectivityManager.activeNetwork ?: return WifiConnectionInfo(isWifiConnected = false)
        val caps = connectivityManager.getNetworkCapabilities(activeNetwork)
            ?: return WifiConnectionInfo(isWifiConnected = false)
        if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            return WifiConnectionInfo(isWifiConnected = false)
        }
        val transportWifi = caps.transportInfo as? WifiInfo
        return if (transportWifi != null) {
            val ssid = WifiEvaluator.normalizeSsid(transportWifi.ssid)
            val bssid = WifiEvaluator.normalizeBssid(transportWifi.bssid)
            if (ssid != null) {
                WifiConnectionInfo(ssid = ssid, bssid = bssid, isWifiConnected = true)
            } else {
                readLegacyWifiInfoIfConnected() ?: WifiConnectionInfo(isWifiConnected = true)
            }
        } else {
            readLegacyWifiInfoIfConnected() ?: WifiConnectionInfo(isWifiConnected = true)
        }
    }

    @Suppress("DEPRECATION")
    private fun readLegacyWifiInfoIfConnected(): WifiConnectionInfo? {
        val perms = readPermissionAndLocationState()
        if (!perms.hasFineLocation && !perms.hasCoarseLocation) return null
        val legacyInfo = wifiManager.connectionInfo ?: return null
        val ssid = WifiEvaluator.normalizeSsid(legacyInfo.ssid)
        val bssid = WifiEvaluator.normalizeBssid(legacyInfo.bssid)
        return WifiConnectionInfo(
            ssid = ssid,
            bssid = bssid,
            isWifiConnected = legacyInfo.networkId != -1 || ssid != null
        )
    }

    private fun readPermissionAndLocationState(): PermissionAndLocationState {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasNotification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val locationEnabled = LocationManagerCompat.isLocationEnabled(locationManager)

        return PermissionAndLocationState(
            hasFineLocation = hasFine,
            hasCoarseLocation = hasCoarse,
            hasNotificationPermission = hasNotification,
            isSystemLocationEnabled = locationEnabled
        )
    }

    private fun schedulePeriodicBackgroundCheck() {
        val workRequest = PeriodicWorkRequestBuilder<WifiPresenceCheckWorker>(
            15,
            TimeUnit.MINUTES
        ).build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }

    companion object {
        private const val WORK_NAME = "ori_wifi_presence_periodic_check"
    }
}
