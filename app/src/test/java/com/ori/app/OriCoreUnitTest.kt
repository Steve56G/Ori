package com.ori.app

import com.ori.app.data.local.entity.HomeReminder
import com.ori.app.data.local.entity.HouseMember
import com.ori.app.data.preferences.HomeNetworkConfig
import com.ori.app.domain.member.MemberAuthorization
import com.ori.app.domain.reminder.ReminderVisibility
import com.ori.app.domain.wifi.HomeMatchStatus
import com.ori.app.domain.wifi.WifiConnectionInfo
import com.ori.app.domain.wifi.WifiEvaluator
import com.ori.app.ui.navigation.OriDestination
import com.ori.app.voice.LocalBriefingGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OriCoreUnitTest {

    @Test
    fun `normalizeSsid removes quotes and rejects unknown ssid`() {
        assertEquals("CasaFibra", WifiEvaluator.normalizeSsid("\"CasaFibra\""))
        assertEquals("CasaFibra", WifiEvaluator.normalizeSsid("CasaFibra"))
        assertNull(WifiEvaluator.normalizeSsid("<unknown ssid>"))
        assertNull(WifiEvaluator.normalizeSsid("   "))
    }

    @Test
    fun `normalizeBssid lowercases and rejects redacted placeholder`() {
        assertEquals("aa:bb:cc:dd:ee:ff", WifiEvaluator.normalizeBssid("AA:BB:CC:DD:EE:FF"))
        assertNull(WifiEvaluator.normalizeBssid("02:00:00:00:00:00"))
        assertNull(WifiEvaluator.normalizeBssid(null))
    }

    @Test
    fun `evaluateHomeMatch distinguishes exact match, mesh node, and away`() {
        val homeConfig = HomeNetworkConfig(
            ssid = "CasaOri",
            bssids = setOf("aa:bb:cc:11:22:33")
        )

        assertEquals(
            HomeMatchStatus.AT_HOME_EXACT,
            WifiEvaluator.evaluateHomeMatch(
                WifiConnectionInfo(ssid = "\"CasaOri\"", bssid = "AA:BB:CC:11:22:33", isWifiConnected = true),
                homeConfig
            )
        )

        assertEquals(
            HomeMatchStatus.SSID_MATCH_NEW_BSSID,
            WifiEvaluator.evaluateHomeMatch(
                WifiConnectionInfo(ssid = "CasaOri", bssid = "aa:bb:cc:99:88:77", isWifiConnected = true),
                homeConfig
            )
        )

        assertEquals(
            HomeMatchStatus.AWAY,
            WifiEvaluator.evaluateHomeMatch(
                WifiConnectionInfo(ssid = "AltraRete", bssid = "aa:bb:cc:11:22:33", isWifiConnected = true),
                homeConfig
            )
        )
    }

    @Test
    fun `cooldown blocks micro-disconnection re-trigger until window expires`() {
        val t0 = 1_000_000L
        val tenMinLater = t0 + 10 * 60_000L
        val thirtyOneMinLater = t0 + 31 * 60_000L

        val activeCooldown = WifiEvaluator.evaluateCooldown(
            lastTriggerTimestampMillis = t0,
            cooldownMinutes = 30L,
            nowMillis = tenMinLater
        )
        assertTrue(activeCooldown.isActive)
        assertEquals(20L, activeCooldown.remainingMinutes)
        assertFalse(
            WifiEvaluator.shouldTriggerReturnHome(
                wasAtHome = false,
                isAtHomeNow = true,
                cooldownStatus = activeCooldown
            )
        )

        val expiredCooldown = WifiEvaluator.evaluateCooldown(
            lastTriggerTimestampMillis = t0,
            cooldownMinutes = 30L,
            nowMillis = thirtyOneMinLater
        )
        assertFalse(expiredCooldown.isActive)
        assertTrue(
            WifiEvaluator.shouldTriggerReturnHome(
                wasAtHome = false,
                isAtHomeNow = true,
                cooldownStatus = expiredCooldown
            )
        )
    }

    @Test
    fun `briefing generator builds natural italian summary`() {
        val generator = LocalBriefingGenerator()
        val reminders = listOf(
            HomeReminder(id = 1, titolo = "Lavare i piatti", assignedToMemberId = 1),
            HomeReminder(id = 2, titolo = "Controllare la posta", assignedToMemberId = 1)
        )

        val text = generator.generateReturnHomeBriefing("Marco", reminders, hourOfDay = 19)
        assertTrue(text.contains("Buonasera Marco"))
        assertTrue(text.contains("2 promemoria"))
        assertTrue(text.contains("Lavare i piatti"))
        assertTrue(text.contains("e infine Controllare la posta"))
    }

    @Test
    fun `navigation destinations expose 3 top-level tabs and refresh only on home and reminders`() {
        assertEquals(
            listOf(OriDestination.HOME, OriDestination.REMINDERS, OriDestination.HOUSE_SETTINGS),
            OriDestination.topLevelTabs
        )
        assertTrue(OriDestination.HOME.showsBottomBar)
        assertTrue(OriDestination.REMINDERS.showsBottomBar)
        assertTrue(OriDestination.HOUSE_SETTINGS.showsBottomBar)
        assertFalse(OriDestination.CREATE_REMINDER.showsBottomBar)

        assertTrue(OriDestination.HOME.showsRefreshAction)
        assertTrue(OriDestination.REMINDERS.showsRefreshAction)
        assertFalse(OriDestination.HOUSE_SETTINGS.showsRefreshAction)
        assertFalse(OriDestination.CREATE_REMINDER.showsRefreshAction)

        assertEquals(OriDestination.CREATE_REMINDER, OriDestination.fromRoute("create_reminder"))
        assertEquals(OriDestination.HOME, OriDestination.fromRoute(null))
    }

    @Test
    fun `member authorization enforces creator rules and chief mode override`() {
        val marco = HouseMember(id = 1L, nome = "Marco", isCurrentUser = true, createdByMemberId = null)
        val elena = HouseMember(id = 2L, nome = "Elena", isCurrentUser = false, createdByMemberId = 1L)
        val luca = HouseMember(id = 3L, nome = "Luca", isCurrentUser = false, createdByMemberId = null)
        val giulia = HouseMember(id = 4L, nome = "Giulia", isCurrentUser = false, createdByMemberId = 2L)

        // Marco (owner) can assume/delete Elena, but not Luca or Giulia
        assertTrue(MemberAuthorization.canAssumeMember(elena, marco, deviceOwnerId = 1L))
        assertTrue(MemberAuthorization.canDeleteMember(elena, marco, deviceOwnerId = 1L, totalMembersCount = 4))
        assertFalse(MemberAuthorization.canAssumeMember(luca, marco, deviceOwnerId = 1L))
        assertFalse(MemberAuthorization.canDeleteMember(luca, marco, deviceOwnerId = 1L, totalMembersCount = 4))
        assertFalse(MemberAuthorization.canAssumeMember(giulia, marco, deviceOwnerId = 1L))
        assertFalse(MemberAuthorization.canDeleteMember(giulia, marco, deviceOwnerId = 1L, totalMembersCount = 4))

        // While assuming Elena, Elena can assume/delete Giulia and return to Marco, but cannot delete Marco or Luca
        assertTrue(MemberAuthorization.canAssumeMember(giulia, elena, deviceOwnerId = 1L))
        assertTrue(MemberAuthorization.canDeleteMember(giulia, elena, deviceOwnerId = 1L, totalMembersCount = 4))
        assertTrue(MemberAuthorization.canAssumeMember(marco, elena, deviceOwnerId = 1L))
        assertFalse(MemberAuthorization.canDeleteMember(marco, elena, deviceOwnerId = 1L, totalMembersCount = 4))
        assertFalse(MemberAuthorization.canDeleteMember(luca, elena, deviceOwnerId = 1L, totalMembersCount = 4))

        // Chief mode allows assuming and deleting any other member, except deleting the last remaining member
        assertTrue(MemberAuthorization.canAssumeMember(luca, marco, deviceOwnerId = 1L, isChiefMode = true))
        assertTrue(MemberAuthorization.canDeleteMember(luca, marco, deviceOwnerId = 1L, totalMembersCount = 4, isChiefMode = true))
        assertFalse(MemberAuthorization.canDeleteMember(elena, marco, deviceOwnerId = 1L, totalMembersCount = 1, isChiefMode = true))
        assertFalse(MemberAuthorization.canDeleteMember(marco, marco, deviceOwnerId = 1L, totalMembersCount = 4, isChiefMode = true))
    }

    @Test
    fun `reminder visibility restricts private reminders to creator and assignee unless chief mode is active`() {
        val publicReminder = HomeReminder(
            id = 1L,
            titolo = "Spesa",
            assignedToMemberId = 2L,
            createdByMemberId = 1L,
            privato = false
        )
        val privateReminder = HomeReminder(
            id = 2L,
            titolo = "Sorpresa",
            assignedToMemberId = 2L,
            createdByMemberId = 1L,
            privato = true
        )

        assertTrue(ReminderVisibility.canView(publicReminder, viewerMemberId = 3L))
        assertTrue(ReminderVisibility.canView(privateReminder, viewerMemberId = 1L))
        assertTrue(ReminderVisibility.canView(privateReminder, viewerMemberId = 2L))
        assertFalse(ReminderVisibility.canView(privateReminder, viewerMemberId = 3L))
        assertTrue(ReminderVisibility.canView(privateReminder, viewerMemberId = 3L, isChiefMode = true))
    }
}
