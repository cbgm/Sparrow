package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.Contact
import com.cbgm.sparrow.core.base.messagepart.domain.model.Expense
import com.cbgm.sparrow.core.base.messagepart.domain.model.File
import com.cbgm.sparrow.core.base.messagepart.domain.model.Image
import com.cbgm.sparrow.core.base.messagepart.domain.model.Location
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.base.messagepart.domain.model.Poll
import com.cbgm.sparrow.core.base.messagepart.domain.model.Video
import com.cbgm.sparrow.core.base.messagepart.domain.model.Voice
import com.cbgm.sparrow.feature.attachments.domain.model.AttachmentMessageContext
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository

/**
 * Stores the attachment parts of a message the user is sending, ready for upload. A forwarded part is read from the
 * stored part it comes from, so that one is downloaded first when it never was.
 */
class PersistOutgoingAttachmentsUseCase(
    private val repository: MessageAttachmentOperationsRepository,
    private val downloadAttachment: DownloadAttachmentUseCase
) {
    suspend operator fun invoke(
        messageId: String,
        parts: List<MessagePart>,
        context: AttachmentMessageContext
    ): Result<List<MessagePart>> {
        parts.flatMap { part -> part.storedSourceIds() }.forEach { partId ->
            downloadAttachment(partId).onFailure { error -> return Result.failure(error) }
        }
        return repository.persistOutgoing(messageId, parts, context)
    }

    /** The IDs of stored parts this part's content is read from: a part without its own file or content. */
    private fun MessagePart.storedSourceIds(): List<String> =
        when (this) {
            is Image -> listOfNotNull(id.takeIf { localFilePath == null })
            is Video -> listOfNotNull(id.takeIf { localFilePath == null })
            is File -> listOfNotNull(id.takeIf { localFilePath == null })
            is Voice -> listOfNotNull(id.takeIf { localFilePath == null })
            is Location -> listOfNotNull(id.takeIf { latitude == null })
            is Contact -> listOfNotNull(id.takeIf { phoneNumber == null })
            is Expense -> receipt?.storedSourceIds().orEmpty()
            is Poll -> images.flatMap { image -> image.storedSourceIds() }
            else -> emptyList()
        }
}
