package com.cbgm.sparrow.feature.share.domain.model

/**
 * Shared content waiting in memory. "Send to" opens right away; [remainingCount] attachments are still being copied
 * and join [content] one by one. [conversationId] is set once the user picked the chat it goes to.
 */
data class PendingShare(
    val id: String,
    val content: SharedContent,
    val remainingCount: Int,
    val conversationId: String? = null
) {
    val isReady: Boolean get() = remainingCount == 0
}
