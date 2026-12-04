package com.cbgm.sparrow.feature.polls.data.mapper

import com.cbgm.sparrow.data.database.entity.PollDraftEntity
import com.cbgm.sparrow.data.database.entity.PollDraftMediaEntity
import com.cbgm.sparrow.data.database.entity.PollDraftOptionEntity
import com.cbgm.sparrow.feature.media.domain.model.MediaContentType
import com.cbgm.sparrow.feature.media.domain.model.MediaSource
import com.cbgm.sparrow.feature.media.domain.model.VisualMediaSelection
import com.cbgm.sparrow.feature.polls.data.model.StoredPollDraftDto
import com.cbgm.sparrow.feature.polls.domain.model.PollDraft

internal fun PollDraft.toStored(updatedAtEpochMilliseconds: Long): StoredPollDraftDto =
    StoredPollDraftDto(
        draft =
            PollDraftEntity(
                conversationId = groupId,
                question = question,
                description = description,
                expiryEnabled = expiryEnabled,
                expiryMinutes = expiryMinutes,
                allowMultipleSelection = allowMultipleSelection,
                allowVoteChange = allowVoteChange,
                isAnonymous = isAnonymous,
                updatedAtEpochMilliseconds = updatedAtEpochMilliseconds
            ),
        options = options.mapIndexed { position, text -> PollDraftOptionEntity(groupId, position, text) },
        media =
            media.mapIndexed { position, item ->
                PollDraftMediaEntity(
                    conversationId = groupId,
                    mediaId = item.id,
                    position = position,
                    localFilePath = item.localFilePath,
                    thumbnailFilePath = item.thumbnailFilePath,
                    byteSize = item.byteSize,
                    mimeType = item.mimeType,
                    source = item.source.name,
                    sourceReference = item.sourceReference,
                    width = item.width,
                    height = item.height
                )
            }
    )

internal fun StoredPollDraftDto.toDomain(): PollDraft =
    PollDraft(
        groupId = draft.conversationId,
        question = draft.question,
        description = draft.description,
        options = options.sortedBy(PollDraftOptionEntity::position).map(PollDraftOptionEntity::text),
        media = media.sortedBy(PollDraftMediaEntity::position).mapNotNull(PollDraftMediaEntity::toDomain),
        expiryEnabled = draft.expiryEnabled,
        expiryMinutes = draft.expiryMinutes,
        allowMultipleSelection = draft.allowMultipleSelection,
        allowVoteChange = draft.allowVoteChange,
        isAnonymous = draft.isAnonymous,
        updatedAtEpochMilliseconds = draft.updatedAtEpochMilliseconds
    )

/** Null for a row this app version cannot read; the draft keeps the rest. */
private fun PollDraftMediaEntity.toDomain(): VisualMediaSelection? {
    val mediaSource = MediaSource.entries.firstOrNull { it.name == source } ?: return null
    return VisualMediaSelection(
        id = mediaId,
        localFilePath = localFilePath,
        byteSize = byteSize,
        mimeType = mimeType,
        source = mediaSource,
        sourceReference = sourceReference,
        type = MediaContentType.IMAGE,
        thumbnailFilePath = thumbnailFilePath,
        width = width,
        height = height
    )
}
