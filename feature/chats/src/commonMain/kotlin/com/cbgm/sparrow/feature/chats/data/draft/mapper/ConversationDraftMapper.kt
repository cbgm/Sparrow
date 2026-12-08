package com.cbgm.sparrow.feature.chats.data.draft.mapper

import com.cbgm.sparrow.data.database.entity.ConversationDraftEntity
import com.cbgm.sparrow.data.database.entity.ConversationDraftMediaEntity
import com.cbgm.sparrow.data.database.entity.ConversationDraftMediaKind
import com.cbgm.sparrow.feature.chats.domain.model.draft.ConversationDraft
import com.cbgm.sparrow.feature.media.domain.model.FileMediaSelection
import com.cbgm.sparrow.feature.media.domain.model.MediaContentType
import com.cbgm.sparrow.feature.media.domain.model.MediaSelection
import com.cbgm.sparrow.feature.media.domain.model.MediaSource
import com.cbgm.sparrow.feature.media.domain.model.VisualMediaSelection

internal fun ConversationDraft.toEntity(updatedAtEpochMilliseconds: Long): ConversationDraftEntity =
    ConversationDraftEntity(
        conversationId = conversationId,
        text = text,
        replyToMessageId = replyToMessageId,
        updatedAtEpochMilliseconds = updatedAtEpochMilliseconds
    )

internal fun ConversationDraft.toMediaEntities(): List<ConversationDraftMediaEntity> =
    media.mapIndexed { position, item -> item.toEntity(conversationId, position) }

internal fun ConversationDraftEntity.toDomain(media: List<ConversationDraftMediaEntity>): ConversationDraft =
    ConversationDraft(
        conversationId = conversationId,
        text = text,
        replyToMessageId = replyToMessageId,
        media = media.sortedBy(ConversationDraftMediaEntity::position).mapNotNull(ConversationDraftMediaEntity::toDomain)
    )

private fun MediaSelection.toEntity(conversationId: String, position: Int): ConversationDraftMediaEntity =
    when (this) {
        is VisualMediaSelection ->
            ConversationDraftMediaEntity(
                conversationId = conversationId,
                mediaId = id,
                position = position,
                kind =
                    when (type) {
                        MediaContentType.IMAGE -> ConversationDraftMediaKind.IMAGE.name
                        MediaContentType.VIDEO -> ConversationDraftMediaKind.VIDEO.name
                    },
                localFilePath = localFilePath,
                thumbnailFilePath = thumbnailFilePath,
                byteSize = byteSize,
                mimeType = mimeType,
                source = source.name,
                sourceReference = sourceReference,
                fileName = null,
                width = width,
                height = height,
                durationMilliseconds = durationMilliseconds
            )

        is FileMediaSelection ->
            ConversationDraftMediaEntity(
                conversationId = conversationId,
                mediaId = id,
                position = position,
                kind = ConversationDraftMediaKind.FILE.name,
                localFilePath = localFilePath,
                thumbnailFilePath = null,
                byteSize = byteSize,
                mimeType = mimeType,
                source = source.name,
                sourceReference = sourceReference,
                fileName = fileName,
                width = null,
                height = null,
                durationMilliseconds = null
            )
    }

/** Null for a row this app version cannot read; the draft keeps the rest. */
private fun ConversationDraftMediaEntity.toDomain(): MediaSelection? {
    val mediaSource = MediaSource.entries.firstOrNull { it.name == source } ?: return null
    return when (ConversationDraftMediaKind.entries.firstOrNull { it.name == kind }) {
        ConversationDraftMediaKind.IMAGE -> visual(mediaSource, MediaContentType.IMAGE)
        ConversationDraftMediaKind.VIDEO -> visual(mediaSource, MediaContentType.VIDEO)
        ConversationDraftMediaKind.FILE ->
            FileMediaSelection(
                id = mediaId,
                localFilePath = localFilePath,
                byteSize = byteSize,
                mimeType = mimeType,
                source = mediaSource,
                sourceReference = sourceReference,
                fileName = fileName.orEmpty()
            )

        null -> null
    }
}

private fun ConversationDraftMediaEntity.visual(source: MediaSource, type: MediaContentType): VisualMediaSelection =
    VisualMediaSelection(
        id = mediaId,
        localFilePath = localFilePath,
        byteSize = byteSize,
        mimeType = mimeType,
        source = source,
        sourceReference = sourceReference,
        type = type,
        thumbnailFilePath = thumbnailFilePath,
        width = width,
        height = height,
        durationMilliseconds = durationMilliseconds
    )
