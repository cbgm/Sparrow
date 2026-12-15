package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.conversationorchestration.lifecycle.domain.usecase.ApplyPeerProfilePictureUseCase
import com.cbgm.sparrow.protocol.packet.ChatMessagePacket

/** Applies the profile picture a new direct message carries (best effort). */
class UpdateIncomingSenderProfileUseCase(
    private val applyPeerProfilePicture: ApplyPeerProfilePictureUseCase
) {
    suspend operator fun invoke(
        contactId: String,
        packet: ChatMessagePacket
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            applyPeerProfilePicture(contactId, packet.profilePicture)
        }
}
