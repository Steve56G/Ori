package com.ori.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "house_members")
data class HouseMember(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val nome: String,
    val isCurrentUser: Boolean = false,
    val createdByMemberId: Long? = null
)
