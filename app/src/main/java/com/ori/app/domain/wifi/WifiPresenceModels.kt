package com.ori.app.domain.wifi

import com.ori.app.data.preferences.HomeNetworkConfig

data class WifiConnectionInfo(
    val ssid: String? = null,
    val bssid: String? = null,
    val isWifiConnected: Boolean = false
) {
    val hasReadableIdentity: Boolean
        get() = isWifiConnected && !ssid.isNullOrBlank()
}

data class PermissionAndLocationState(
    val hasFineLocation: Boolean = false,
    val hasCoarseLocation: Boolean = false,
    val hasNotificationPermission: Boolean = false,
    val isSystemLocationEnabled: Boolean = false
) {
    val canReadWifiIdentity: Boolean
        get() = hasFineLocation && isSystemLocationEnabled
}

enum class HomeMatchStatus {
    NOT_CONFIGURED,
    AT_HOME_EXACT,
    SSID_MATCH_NEW_BSSID,
    AWAY
}

data class CooldownStatus(
    val isActive: Boolean = false,
    val remainingMillis: Long = 0L
) {
    val remainingMinutes: Long
        get() = if (remainingMillis <= 0L) 0L else (remainingMillis + 59_999L) / 60_000L
}

data class WifiPresenceSnapshot(
    val currentWifi: WifiConnectionInfo = WifiConnectionInfo(),
    val homeConfig: HomeNetworkConfig = HomeNetworkConfig(),
    val permissions: PermissionAndLocationState = PermissionAndLocationState(),
    val matchStatus: HomeMatchStatus = HomeMatchStatus.NOT_CONFIGURED,
    val cooldownMinutes: Long = 30L,
    val cooldownStatus: CooldownStatus = CooldownStatus(),
    val lastTriggerTimestampMillis: Long = 0L
) {
    val isAtHome: Boolean
        get() = matchStatus == HomeMatchStatus.AT_HOME_EXACT
}
