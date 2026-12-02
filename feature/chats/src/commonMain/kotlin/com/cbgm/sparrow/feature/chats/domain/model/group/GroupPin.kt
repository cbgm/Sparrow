package com.cbgm.sparrow.feature.chats.domain.model.group

/** The pinned [message]; [pinnedByContactId] pinned it, null for the local user ([isPinnedByMe]) or an unknown member. */
data class GroupPin(
    val message: GroupMessage,
    val pinnedAtEpochMilliseconds: Long,
    val pinnedByContactId: String? = null,
    val isPinnedByMe: Boolean = false
) {
    init {
        require(pinnedAtEpochMilliseconds > 0L) { "Pinned-at timestamp must be positive" }
    }
}
