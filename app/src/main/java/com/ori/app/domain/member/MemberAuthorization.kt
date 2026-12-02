package com.ori.app.domain.member

import com.ori.app.data.local.entity.HouseMember

object MemberAuthorization {

    fun canAssumeMember(
        target: HouseMember,
        currentUser: HouseMember?,
        deviceOwnerId: Long?,
        isChiefMode: Boolean = false
    ): Boolean {
        if (currentUser?.id == target.id) return false
        if (isChiefMode) return true
        if (deviceOwnerId != null && target.id == deviceOwnerId) return true
        if (currentUser == null) return false
        return target.createdByMemberId != null && target.createdByMemberId == currentUser.id
    }

    fun canDeleteMember(
        target: HouseMember,
        currentUser: HouseMember?,
        deviceOwnerId: Long?,
        totalMembersCount: Int,
        isChiefMode: Boolean = false
    ): Boolean {
        if (totalMembersCount <= 1) return false
        if (currentUser == null || target.id == currentUser.id) return false
        if (isChiefMode) return true
        if (deviceOwnerId != null && target.id == deviceOwnerId) return false
        return target.createdByMemberId != null && target.createdByMemberId == currentUser.id
    }
}
