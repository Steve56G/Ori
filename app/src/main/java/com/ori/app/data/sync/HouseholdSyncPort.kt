package com.ori.app.data.sync

import com.ori.app.data.local.entity.HomeReminder

/**
 * Contract for future multi-user cloud synchronization (e.g., Supabase, Firebase, HTTPS REST).
 * Phase 1 uses [OfflineOnlySyncPort] so Ori operates 100% offline-first.
 */
interface HouseholdSyncPort {
    suspend fun pushReminder(reminder: HomeReminder)
    suspend fun updatePresence(memberId: Long, isAtHome: Boolean, timestampMillis: Long)
    suspend fun syncPending(): Result<Unit>
}

class OfflineOnlySyncPort : HouseholdSyncPort {
    override suspend fun pushReminder(reminder: HomeReminder) = Unit

    override suspend fun updatePresence(memberId: Long, isAtHome: Boolean, timestampMillis: Long) = Unit

    override suspend fun syncPending(): Result<Unit> = Result.success(Unit)
}
