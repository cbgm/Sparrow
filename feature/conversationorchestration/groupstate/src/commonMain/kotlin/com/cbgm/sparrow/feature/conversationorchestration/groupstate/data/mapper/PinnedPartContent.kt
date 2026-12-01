package com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.mapper

import com.cbgm.sparrow.core.base.messagepart.data.model.ContactDto
import com.cbgm.sparrow.core.base.messagepart.data.model.FileDto
import com.cbgm.sparrow.core.base.messagepart.data.model.ImageDto
import com.cbgm.sparrow.core.base.messagepart.data.model.LocationDto
import com.cbgm.sparrow.core.base.messagepart.data.model.MessagePartDto
import com.cbgm.sparrow.core.base.messagepart.data.model.VideoDto
import com.cbgm.sparrow.core.base.messagepart.data.model.VoiceDto
import com.cbgm.sparrow.protocol.attachment.MessagePartContentSource
import com.cbgm.sparrow.protocol.message.GroupMessageContent

/**
 * A pinned message is a snapshot of its parts, read by members who never received the message itself. A contact card
 * or location lacks content until the content itself came with it (a blob may be gone at its node by the time a member
 * joins); a picture, video, file or voice message until its blob reference did.
 */
internal fun MessagePartDto.lacksPinnedContent(): Boolean =
    when (this) {
        is ContactDto -> phoneNumber == null
        is LocationDto -> latitude == null
        is ImageDto -> blob == null
        is VideoDto -> blob == null
        is FileDto -> blob == null
        is VoiceDto -> blob == null
        else -> false
    }

/**
 * The snapshot [content] of message [messageId] completed from the stored message: blob references of pictures,
 * videos, files and voice messages, and the content of contact cards and locations.
 */
internal suspend fun completePinnedContent(
    content: GroupMessageContent,
    messageId: String,
    source: MessagePartContentSource
): GroupMessageContent {
    val stored = source.parts(messageId).associateBy(MessagePartDto::id)
    return content.copy(parts = content.parts.map { part -> part.completedFrom(stored[part.id], source) })
}

private suspend fun MessagePartDto.completedFrom(
    stored: MessagePartDto?,
    source: MessagePartContentSource
): MessagePartDto =
    when (this) {
        is ContactDto -> {
            val withBlob = (stored as? ContactDto)?.copy(displayName = displayName, phoneNumber = phoneNumber) ?: this
            if (withBlob.phoneNumber != null) {
                withBlob
            } else {
                source.contact(id)?.let { card -> withBlob.copy(displayName = card.displayName, phoneNumber = card.phoneNumber) } ?: withBlob
            }
        }
        is LocationDto -> {
            val withBlob = (stored as? LocationDto)?.copy(latitude = latitude, longitude = longitude) ?: this
            if (withBlob.latitude != null) {
                withBlob
            } else {
                source.location(id)?.let { point -> withBlob.copy(latitude = point.latitude, longitude = point.longitude) } ?: withBlob
            }
        }
        is ImageDto -> if (blob == null) (stored as? ImageDto) ?: this else this
        is VideoDto -> if (blob == null) (stored as? VideoDto) ?: this else this
        is FileDto -> if (blob == null) (stored as? FileDto) ?: this else this
        is VoiceDto -> if (blob == null) (stored as? VoiceDto) ?: this else this
        else -> this
    }
