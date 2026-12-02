package com.ori.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "home_reminders",
    foreignKeys = [
        ForeignKey(
            entity = HouseMember::class,
            parentColumns = ["id"],
            childColumns = ["assignedToMemberId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["assignedToMemberId"]),
        Index(value = ["createdByMemberId"])
    ]
)
data class HomeReminder(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val titolo: String,
    val assignedToMemberId: Long,
    val createdByMemberId: Long? = null,
    val privato: Boolean = false,
    val triggerOnReturnHome: Boolean = true,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
