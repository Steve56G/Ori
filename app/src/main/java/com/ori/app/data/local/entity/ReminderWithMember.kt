package com.ori.app.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation

data class ReminderWithMember(
    @Embedded
    val reminder: HomeReminder,
    @Relation(
        parentColumn = "assignedToMemberId",
        entityColumn = "id"
    )
    val member: HouseMember,
    @Relation(
        parentColumn = "createdByMemberId",
        entityColumn = "id"
    )
    val creator: HouseMember? = null
)
