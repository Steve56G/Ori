package com.ori.app.domain.wifi

import com.ori.app.data.preferences.HomeNetworkConfig

object WifiEvaluator {

    private const val UNKNOWN_SSID = "<unknown ssid>"
    private const val REDACTED_BSSID = "02:00:00:00:00:00"

    fun normalizeSsid(rawSsid: String?): String? {
        if (rawSsid.isNullOrBlank()) return null
        val unquoted = rawSsid.trim().removeSurrounding("\"")
        if (unquoted.isBlank() || unquoted.equals(UNKNOWN_SSID, ignoreCase = true)) {
            return null
        }
        return unquoted
    }

    fun normalizeBssid(rawBssid: String?): String? {
        if (rawBssid.isNullOrBlank()) return null
        val normalized = rawBssid.trim().lowercase()
        if (normalized == REDACTED_BSSID || normalized == "00:00:00:00:00:00") {
            return null
        }
        return normalized
    }

    fun evaluateHomeMatch(
        currentWifi: WifiConnectionInfo,
        homeConfig: HomeNetworkConfig
    ): HomeMatchStatus {
        if (!homeConfig.isConfigured) return HomeMatchStatus.NOT_CONFIGURED
        if (!currentWifi.isWifiConnected) return HomeMatchStatus.AWAY

        val currentSsid = normalizeSsid(currentWifi.ssid) ?: return HomeMatchStatus.AWAY
        val configuredSsid = normalizeSsid(homeConfig.ssid) ?: return HomeMatchStatus.NOT_CONFIGURED
        if (currentSsid != configuredSsid) return HomeMatchStatus.AWAY

        val configuredBssids = homeConfig.bssids.mapNotNull(::normalizeBssid).toSet()
        if (configuredBssids.isEmpty()) {
            return HomeMatchStatus.AT_HOME_EXACT
        }

        val currentBssid = normalizeBssid(currentWifi.bssid)
        return when {
            currentBssid == null -> HomeMatchStatus.AWAY
            currentBssid in configuredBssids -> HomeMatchStatus.AT_HOME_EXACT
            else -> HomeMatchStatus.SSID_MATCH_NEW_BSSID
        }
    }

    fun evaluateCooldown(
        lastTriggerTimestampMillis: Long,
        cooldownMinutes: Long,
        nowMillis: Long
    ): CooldownStatus {
        if (cooldownMinutes <= 0L || lastTriggerTimestampMillis <= 0L) {
            return CooldownStatus(isActive = false, remainingMillis = 0L)
        }
        val cooldownMillis = cooldownMinutes * 60_000L
        val elapsedMillis = (nowMillis - lastTriggerTimestampMillis).coerceAtLeast(0L)
        val remaining = (cooldownMillis - elapsedMillis).coerceAtLeast(0L)
        return CooldownStatus(
            isActive = remaining > 0L,
            remainingMillis = remaining
        )
    }

    fun shouldTriggerReturnHome(
        wasAtHome: Boolean,
        isAtHomeNow: Boolean,
        cooldownStatus: CooldownStatus
    ): Boolean {
        return !wasAtHome && isAtHomeNow && !cooldownStatus.isActive
    }
}
