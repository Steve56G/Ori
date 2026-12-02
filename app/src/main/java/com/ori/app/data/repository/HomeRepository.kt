package com.ori.app.data.repository

import com.ori.app.data.local.dao.HomeReminderDao
import com.ori.app.data.local.dao.HouseMemberDao
import com.ori.app.data.local.entity.HomeReminder
import com.ori.app.data.local.entity.HouseMember
import com.ori.app.data.local.entity.ReminderWithMember
import com.ori.app.data.preferences.OriPreferencesStore
import com.ori.app.data.sync.HouseholdSyncPort
import com.ori.app.data.sync.OfflineOnlySyncPort
import com.ori.app.domain.member.MemberAuthorization
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class HomeRepository(
    private val memberDao: HouseMemberDao,
    private val reminderDao: HomeReminderDao,
    private val preferencesStore: OriPreferencesStore,
    private val syncPort: HouseholdSyncPort = OfflineOnlySyncPort()
) {
    private val seedMutex = Mutex()

    val members: Flow<List<HouseMember>> = memberDao.observeAllMembers()
    val currentUser: Flow<HouseMember?> = memberDao.observeCurrentUser()
    val remindersWithMembers: Flow<List<ReminderWithMember>> =
        reminderDao.observeRemindersWithMembers()

    suspend fun ensureSeeded() {
        seedMutex.withLock {
            val existing = memberDao.getAllMembersOnce()
            if (existing.isNotEmpty()) {
                val fallbackOwnerId = memberDao.getCurrentUser()?.id ?: existing.first().id
                preferencesStore.setDeviceOwnerMemberIdIfUnset(fallbackOwnerId)
                return
            }

            val marcoId = memberDao.insertMember(
                HouseMember(nome = "Marco", isCurrentUser = true, createdByMemberId = null)
            )
            preferencesStore.setDeviceOwnerMemberIdIfUnset(marcoId)

            val elenaId = memberDao.insertMember(
                HouseMember(nome = "Elena", isCurrentUser = false, createdByMemberId = marcoId)
            )
            val lucaId = memberDao.insertMember(
                HouseMember(nome = "Luca", isCurrentUser = false, createdByMemberId = null)
            )

            val now = System.currentTimeMillis()
            val initialReminders = listOf(
                HomeReminder(
                    titolo = "Lavare i piatti dopo pranzo",
                    assignedToMemberId = marcoId,
                    createdByMemberId = elenaId,
                    privato = false,
                    triggerOnReturnHome = true,
                    createdAt = now - 3_600_000L
                ),
                HomeReminder(
                    titolo = "Controllare la posta nella cassetta",
                    assignedToMemberId = marcoId,
                    createdByMemberId = marcoId,
                    privato = true,
                    triggerOnReturnHome = true,
                    createdAt = now - 1_800_000L
                ),
                HomeReminder(
                    titolo = "Annaffiare le piante sul balcone",
                    assignedToMemberId = elenaId,
                    createdByMemberId = marcoId,
                    privato = false,
                    triggerOnReturnHome = true,
                    createdAt = now - 1_200_000L
                ),
                HomeReminder(
                    titolo = "Comprare regalo di compleanno",
                    assignedToMemberId = elenaId,
                    createdByMemberId = marcoId,
                    privato = true,
                    triggerOnReturnHome = true,
                    createdAt = now - 900_000L
                ),
                HomeReminder(
                    titolo = "Portare fuori la raccolta differenziata",
                    assignedToMemberId = lucaId,
                    createdByMemberId = lucaId,
                    privato = false,
                    triggerOnReturnHome = true,
                    createdAt = now - 600_000L
                )
            )
            reminderDao.insertAll(initialReminders)
        }
    }

    suspend fun getCurrentUser(): HouseMember? = memberDao.getCurrentUser()

    suspend fun addMember(
        name: String,
        creatorMemberIdOverride: Long? = null
    ): Long? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val creatorId = creatorMemberIdOverride ?: memberDao.getCurrentUser()?.id
        return memberDao.insertMember(
            HouseMember(
                nome = trimmed,
                isCurrentUser = false,
                createdByMemberId = creatorId
            )
        )
    }

    suspend fun assumeMember(
        targetMemberId: Long,
        isChiefMode: Boolean
    ): Result<HouseMember> {
        val currentUser = memberDao.getCurrentUser()
        val target = memberDao.getMemberById(targetMemberId)
            ?: return Result.failure(IllegalStateException("Membro non trovato"))
        val deviceOwnerId = preferencesStore.getSnapshot().deviceOwnerMemberId

        if (!MemberAuthorization.canAssumeMember(target, currentUser, deviceOwnerId, isChiefMode)) {
            return Result.failure(
                IllegalStateException("Puoi assumere solo i membri che hai creato tu")
            )
        }

        memberDao.setCurrentUser(targetMemberId)
        return Result.success(target)
    }

    suspend fun returnToOwnerProfile(): Result<HouseMember> {
        val ownerId = preferencesStore.getSnapshot().deviceOwnerMemberId
            ?: return Result.failure(IllegalStateException("Profilo titolare non trovato"))
        val owner = memberDao.getMemberById(ownerId)
            ?: return Result.failure(IllegalStateException("Profilo titolare non più disponibile"))
        memberDao.setCurrentUser(owner.id)
        return Result.success(owner)
    }

    suspend fun deleteMember(
        targetMemberId: Long,
        isChiefMode: Boolean
    ): Result<String> {
        val currentUser = memberDao.getCurrentUser()
        val target = memberDao.getMemberById(targetMemberId)
            ?: return Result.failure(IllegalStateException("Membro non trovato"))
        val totalMembers = memberDao.getMemberCount()
        val deviceOwnerId = preferencesStore.getSnapshot().deviceOwnerMemberId

        if (!MemberAuthorization.canDeleteMember(
                target = target,
                currentUser = currentUser,
                deviceOwnerId = deviceOwnerId,
                totalMembersCount = totalMembers,
                isChiefMode = isChiefMode
            )
        ) {
            return Result.failure(
                IllegalStateException("Solo chi ha creato questo membro può eliminarlo")
            )
        }

        reminderDao.clearCreatorReferences(targetMemberId)
        memberDao.deleteMemberById(targetMemberId)

        if (deviceOwnerId == targetMemberId && currentUser != null) {
            preferencesStore.setDeviceOwnerMemberId(currentUser.id)
        }
        return Result.success(target.nome)
    }

    suspend fun addReminder(
        title: String,
        assignedToMemberId: Long,
        triggerOnReturnHome: Boolean = true,
        privato: Boolean = false
    ): Long? {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return null
        val creatorId = memberDao.getCurrentUser()?.id
        val reminder = HomeReminder(
            titolo = trimmed,
            assignedToMemberId = assignedToMemberId,
            createdByMemberId = creatorId,
            privato = privato,
            triggerOnReturnHome = triggerOnReturnHome,
            isCompleted = false,
            createdAt = System.currentTimeMillis()
        )
        val id = reminderDao.insertReminder(reminder)
        syncPort.pushReminder(reminder.copy(id = id))
        return id
    }

    suspend fun toggleReminderCompleted(reminderId: Long, completed: Boolean) {
        reminderDao.setCompleted(reminderId, completed)
    }

    suspend fun deleteReminder(reminderId: Long) {
        reminderDao.deleteReminder(reminderId)
    }

    suspend fun getPendingReturnRemindersForCurrentUser(): Pair<HouseMember?, List<HomeReminder>> {
        val user = memberDao.getCurrentUser() ?: return null to emptyList()
        val reminders = reminderDao.getPendingReturnRemindersForMember(user.id)
        return user to reminders
    }

    suspend fun reportPresence(memberId: Long, isAtHome: Boolean, timestampMillis: Long) {
        syncPort.updatePresence(memberId, isAtHome, timestampMillis)
    }

    suspend fun syncPending(): Result<Unit> {
        ensureSeeded()
        return syncPort.syncPending()
    }
}
