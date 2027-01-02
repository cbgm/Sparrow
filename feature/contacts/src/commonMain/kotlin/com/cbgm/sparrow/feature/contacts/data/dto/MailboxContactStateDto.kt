package com.cbgm.sparrow.feature.contacts.data.dto

internal data class MailboxContactStateDto(
    val contactId: String,
    val hasMutualIdentity: Boolean,
    val hasRoutingId: Boolean,
    val hasDirectConversation: Boolean,
    val sharesActiveGroup: Boolean
)
