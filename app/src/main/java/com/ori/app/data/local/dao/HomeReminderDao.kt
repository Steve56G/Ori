package com.ori.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.ori.app.data.local.entity.HomeReminder
import com.ori.app.data.local.entity.ReminderWithMember
import kotlinx.coroutines.flow.Flow

@Dao
interface HomeReminderDao {

    @Transaction
    @Query("SELECT * FROM home_reminders ORDER BY isCompleted ASC, createdAt DESC")
    fun observeRemindersWithMembers(): Flow<List<ReminderWithMember>>

    @Query(
        """
        SELECT * FROM home_reminders
        WHERE assignedToMemberId = :memberId
          AND triggerOnReturnHome = 1
          AND isCompleted = 0
        ORDER BY createdAt ASC
        """
    )
    suspend fun getPendingReturnRemindersForMember(memberId: Long): List<HomeReminder>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: HomeReminder): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(reminders: List<HomeReminder>)

    @Query("UPDATE home_reminders SET isCompleted = :completed WHERE id = :reminderId")
    suspend fun setCompleted(reminderId: Long, completed: Boolean)

    @Query("UPDATE home_reminders SET createdByMemberId = NULL WHERE createdByMemberId = :memberId")
    suspend fun clearCreatorReferences(memberId: Long)

    @Query("DELETE FROM home_reminders WHERE id = :reminderId")
    suspend fun deleteReminder(reminderId: Long)
}
