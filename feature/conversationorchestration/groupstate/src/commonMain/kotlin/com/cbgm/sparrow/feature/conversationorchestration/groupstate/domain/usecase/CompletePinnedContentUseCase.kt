package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository.GroupPinRepository

/**
 * Pins this device sent as an admin before a pinned picture, video, file, voice message, contact card or location
 * travelled with its content: they are completed from the stored message and marked unpublished, so they are sent to
 * the members again (same version) and a member who never received the message can open them. Returns how many.
 */
class CompletePinnedContentUseCase(
    private val pinRepository: GroupPinRepository,
    private val requireGroupAdminContext: RequireGroupAdminContextUseCase,
    private val loadPinnableMessageParts: LoadPinnableMessagePartsUseCase
) {
    suspend operator fun invoke(): Result<Int> =
        safeSuspendCall(logFailure = false) {
            pinRepository.findIncompletePins().getOrThrow().count { pin ->
                requireGroupAdminContext(pin.groupId, ADMIN_ACTION).isSuccess &&
                    pinRepository
                        .completeParts(pin.groupId, loadPinnableMessageParts(pin.messageId).getOrThrow())
                        .getOrThrow()
            }
        }

    private companion object {
        const val ADMIN_ACTION = "group pin"
    }
}
