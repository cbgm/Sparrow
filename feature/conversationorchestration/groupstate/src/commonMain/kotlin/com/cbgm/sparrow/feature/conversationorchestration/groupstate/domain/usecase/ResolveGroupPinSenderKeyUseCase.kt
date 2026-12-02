package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.StoredMessage

/**
 * The signing key of the member who wrote a pinned message, so every member can verify the pin snapshot.
 * Membership knows the epoch key of current members; an earlier sender falls back to their pinned identity.
 */
class ResolveGroupPinSenderKeyUseCase(
    private val resolveGroupMemberSigningKey: ResolveGroupMemberSigningKeyUseCase
) {
    suspend operator fun invoke(groupId: String, message: StoredMessage): Result<ByteArray> =
        safeSuspendCall(logFailure = false) {
            if (!message.isMine) {
                requireNotNull(message.senderContactId) { "Incoming group message has no sender contact" }
            }
            val senderKey =
                resolveGroupMemberSigningKey(groupId, message.isMine, message.senderContactId).getOrThrow()
                    ?: error("Pinned message sender identity was not found")
            require(senderKey.isNotEmpty()) { "Pinned message sender identity was not found" }
            senderKey
        }
}
