package com.ori.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.ori.app.data.local.entity.HouseMember
import kotlinx.coroutines.flow.Flow

@Dao
interface HouseMemberDao {

    @Query("SELECT * FROM house_members ORDER BY id ASC")
    fun observeAllMembers(): Flow<List<HouseMember>>

    @Query("SELECT * FROM house_members WHERE isCurrentUser = 1 LIMIT 1")
    fun observeCurrentUser(): Flow<HouseMember?>

    @Query("SELECT * FROM house_members WHERE isCurrentUser = 1 LIMIT 1")
    suspend fun getCurrentUser(): HouseMember?

    @Query("SELECT * FROM house_members WHERE id = :memberId LIMIT 1")
    suspend fun getMemberById(memberId: Long): HouseMember?

    @Query("SELECT COUNT(*) FROM house_members")
    suspend fun getMemberCount(): Int

    @Query("SELECT * FROM house_members ORDER BY id ASC")
    suspend fun getAllMembersOnce(): List<HouseMember>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: HouseMember): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(members: List<HouseMember>): List<Long>

    @Query("UPDATE house_members SET isCurrentUser = 0")
    suspend fun clearCurrentUser()

    @Query("UPDATE house_members SET isCurrentUser = 1 WHERE id = :memberId")
    suspend fun markCurrentUser(memberId: Long)

    @Query("DELETE FROM house_members WHERE id = :memberId")
    suspend fun deleteMemberById(memberId: Long): Int

    @Transaction
    suspend fun setCurrentUser(memberId: Long) {
        clearCurrentUser()
        markCurrentUser(memberId)
    }
}
