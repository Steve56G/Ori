package com.ori.app.domain.reminder

import com.ori.app.data.local.entity.HomeReminder

object ReminderVisibility {

    fun canView(
        reminder: HomeReminder,
        viewerMemberId: Long?,
        isChiefMode: Boolean = false
    ): Boolean {
        if (!reminder.privato) return true
        if (isChiefMode) return true
        if (viewerMemberId == null) return false
        return reminder.createdByMemberId == viewerMemberId ||
            reminder.assignedToMemberId == viewerMemberId
    }
}
