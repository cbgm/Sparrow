package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.Contact
import com.cbgm.sparrow.core.base.messagepart.domain.model.Location
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.attachments.domain.usecase.GetMessagePartsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.LoadAttachmentContentUseCase

/**
 * The stored parts of message [messageId] for its pin snapshot: with their blob references, and contact cards and
 * locations with their content, which a member who never received the message cannot read from a blob. A card or
 * location whose content cannot be read stays without it.
 */
class LoadPinnableMessagePartsUseCase(
    private val getMessageParts: GetMessagePartsUseCase,
    private val loadAttachmentContent: LoadAttachmentContentUseCase
) {
    suspend operator fun invoke(messageId: String): Result<List<MessagePart>> =
        safeSuspendCall(logFailure = false) {
            getMessageParts(messageId).getOrThrow().map { part ->
                when (part) {
                    is Contact -> part.withContent()
                    is Location -> part.withContent()
                    else -> part
                }
            }
        }

    private suspend fun Contact.withContent(): Contact {
        if (phoneNumber != null) return this
        val card = loadAttachmentContent.contact(id).getOrNull() ?: return this
        return copy(displayName = card.displayName, phoneNumber = card.phoneNumber)
    }

    private suspend fun Location.withContent(): Location {
        if (latitude != null) return this
        val point = loadAttachmentContent.location(id).getOrNull() ?: return this
        return copy(latitude = point.latitude, longitude = point.longitude)
    }
}
