package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model

/**
 * A pinned message is a snapshot of its parts. A member who joined later never received the message, so the snapshot
 * carries what the message's blobs would hold (contact cards, locations) and the blob references (pictures, videos,
 * files, voice messages). An admin sends a snapshot that lacked them again under the same version.
 */
object PinnedPartContentPolicy {
    /** The same version of the same pinned message, sent again with its content completed: it replaces the stored one. */
    fun refreshes(current: GroupPinState?, incoming: GroupPinState): Boolean =
        current != null &&
            current.messageId != null &&
            current.messageId == incoming.messageId &&
            current.changedAtEpochMilliseconds == incoming.changedAtEpochMilliseconds
}
