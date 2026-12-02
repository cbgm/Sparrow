package com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository

import com.cbgm.sparrow.core.base.messagepart.domain.model.Poll
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.PollHolder

/** Polls of a group's pinned message, for a device that only has the pin and never received the message. */
interface PinnedGroupPollRepository {
    /** The pin of [groupId] when it holds message [messageId], or null. */
    suspend fun findHolder(groupId: String, messageId: String): Result<PollHolder.Pin?>

    /** Poll [pollId] of the message [messageId] pinned in [groupId], or null. */
    suspend fun findPoll(groupId: String, messageId: String, pollId: String): Result<Poll?>

    /**
     * Replaces the poll with [poll]'s ID in the pinned message [messageId] of [groupId]. Returns false when the pin
     * changed meanwhile (another message was pinned, or the pin was unpinned).
     */
    suspend fun savePoll(groupId: String, messageId: String, poll: Poll): Result<Boolean>
}
