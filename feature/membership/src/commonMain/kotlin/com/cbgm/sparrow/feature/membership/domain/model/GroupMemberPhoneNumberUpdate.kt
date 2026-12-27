package com.cbgm.sparrow.feature.membership.domain.model

/** An admin signed epoch [epoch] of [groupId] with [contactId]'s new [phoneNumber]. */
data class GroupMemberPhoneNumberUpdate(
    val groupId: String,
    val contactId: String,
    val phoneNumber: String,
    val epoch: Int,
    val updatedAtEpochMilliseconds: Long
)
