package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.Poll
import com.cbgm.sparrow.core.base.messagepart.domain.model.PollPolicy
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupPinState
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.PinnedPollVoterPolicy

/**
 * The pin as it is sent: a pinned poll carries the votes cast so far (from the message when this device has it,
 * otherwise from the pin), with every voter named by their group signing key ([PinnedPollVoterPolicy]). A voter
 * whose key is unknown here is left out.
 */
class SharePinnedPollVotersUseCase(
    private val attachmentRepository: MessageAttachmentOperationsRepository,
    private val resolveGroupMemberSigningKey: ResolveGroupMemberSigningKeyUseCase
) {
    suspend operator fun invoke(pin: GroupPinState): Result<GroupPinState> =
        safeSuspendCall(logFailure = false) {
            val messageId = pin.messageId
            val parts = pin.parts
            if (messageId == null || parts == null || parts.none { part -> part is Poll }) return@safeSuspendCall pin
            val stored = attachmentRepository.messageParts(messageId).getOrThrow().filterIsInstance<Poll>().associateBy(Poll::id)
            pin.copy(parts = parts.map { part -> if (part is Poll) shared(pin.groupId, stored[part.id] ?: part) else part })
        }

    private suspend fun shared(groupId: String, poll: Poll): Poll {
        val keys = mutableMapOf<String, String?>()

        suspend fun sharedVoter(voterId: String): String? =
            keys.getOrPut(voterId) {
                if (PinnedPollVoterPolicy.signingKeyOf(voterId) != null) {
                    voterId
                } else {
                    val isMine = voterId == PollPolicy.LOCAL_VOTER_ID
                    resolveGroupMemberSigningKey(groupId, isMine, voterId.takeUnless { isMine })
                        .getOrNull()
                        ?.let(PinnedPollVoterPolicy::voterOf)
                }
            }
        return poll.copy(
            options = poll.options.map { option ->
                option.copy(voterIds = option.voterIds.mapNotNullTo(linkedSetOf()) { voterId -> sharedVoter(voterId) })
            }
        )
    }
}
