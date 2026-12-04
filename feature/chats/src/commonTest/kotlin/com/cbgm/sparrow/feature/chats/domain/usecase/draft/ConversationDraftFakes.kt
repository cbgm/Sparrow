package com.cbgm.sparrow.feature.chats.domain.usecase.draft

import com.cbgm.sparrow.feature.chats.domain.model.draft.ConversationDraft
import com.cbgm.sparrow.feature.chats.domain.repository.draft.ConversationDraftRepository
import com.cbgm.sparrow.feature.media.domain.model.FileMediaSelection
import com.cbgm.sparrow.feature.media.domain.model.MediaContentType
import com.cbgm.sparrow.feature.media.domain.model.MediaSource
import com.cbgm.sparrow.feature.media.domain.model.StoredMediaSelectionPaths
import com.cbgm.sparrow.feature.media.domain.model.VisualMediaSelection
import com.cbgm.sparrow.feature.media.domain.repository.MediaSelectionFileRepository
import com.cbgm.sparrow.feature.polls.domain.model.PollDraft
import com.cbgm.sparrow.feature.polls.domain.repository.PollDraftRepository

internal class FakeConversationDraftRepository(
    vararg drafts: ConversationDraft
) : ConversationDraftRepository {
    val drafts = drafts.associateBy(ConversationDraft::conversationId).toMutableMap()
    val discarded = mutableListOf<String>()
    var deletedWithoutConversation = false

    override suspend fun find(conversationId: String): Result<ConversationDraft?> = Result.success(drafts[conversationId])

    override suspend fun save(draft: ConversationDraft): Result<Unit> {
        drafts[draft.conversationId] = draft
        return Result.success(Unit)
    }

    override suspend fun delete(conversationId: String): Result<Unit> {
        drafts.remove(conversationId)
        return Result.success(Unit)
    }

    override suspend fun discard(conversationId: String): Result<Unit> {
        discarded += conversationId
        return delete(conversationId)
    }

    override suspend fun deleteWithoutConversation(): Result<Unit> {
        deletedWithoutConversation = true
        return Result.success(Unit)
    }

    override suspend fun findMediaFilePaths(): Result<Set<String>> =
        Result.success(
            drafts.values.flatMap { draft ->
                draft.media.flatMap { listOfNotNull(it.localFilePath, (it as? VisualMediaSelection)?.thumbnailFilePath) }
            }.toSet()
        )
}

internal class FakeMediaSelectionFileRepository(
    vararg existing: String
) : MediaSelectionFileRepository {
    val files = existing.toMutableSet()
    var keptByStaleCleanup: Set<String>? = null

    override suspend fun save(id: String, bytes: ByteArray, previewBytes: ByteArray?): Result<StoredMediaSelectionPaths> =
        error("Not used")

    override suspend fun read(localFilePath: String): Result<ByteArray> = error("Not used")

    override suspend fun delete(localFilePath: String): Result<Unit> {
        files.remove(localFilePath)
        return Result.success(Unit)
    }

    override suspend fun exists(localFilePath: String): Result<Boolean> = Result.success(localFilePath in files)

    override suspend fun deleteStale(keepPaths: Set<String>): Result<Unit> {
        keptByStaleCleanup = keepPaths
        files.retainAll(keepPaths)
        return Result.success(Unit)
    }
}

internal class FakePollDraftRepository(
    vararg drafts: PollDraft
) : PollDraftRepository {
    val drafts = drafts.associateBy(PollDraft::groupId).toMutableMap()

    override suspend fun find(groupId: String): Result<PollDraft?> = Result.success(drafts[groupId])

    override suspend fun save(draft: PollDraft): Result<Unit> {
        drafts[draft.groupId] = draft
        return Result.success(Unit)
    }

    override suspend fun delete(groupId: String): Result<Unit> {
        drafts.remove(groupId)
        return Result.success(Unit)
    }

    override suspend fun deleteWithoutGroup(): Result<Unit> = Result.success(Unit)

    override suspend fun findMediaFilePaths(): Result<Set<String>> =
        Result.success(drafts.values.flatMap { draft -> draft.media.flatMap { listOfNotNull(it.localFilePath, it.thumbnailFilePath) } }.toSet())
}

internal fun pollDraft(groupId: String, media: List<VisualMediaSelection>) =
    PollDraft(
        groupId = groupId,
        question = "Where do we eat?",
        description = "",
        options = emptyList(),
        media = media,
        expiryEnabled = false,
        expiryMinutes = "",
        allowMultipleSelection = false,
        allowVoteChange = true,
        isAnonymous = false
    )

internal fun picture(id: String, thumbnail: String? = "$id.preview") =
    VisualMediaSelection(
        id = id,
        localFilePath = "$id.content",
        byteSize = 10L,
        mimeType = "image/jpeg",
        source = MediaSource.GALLERY,
        type = MediaContentType.IMAGE,
        thumbnailFilePath = thumbnail,
        width = 1,
        height = 1
    )

internal fun file(id: String) =
    FileMediaSelection(
        id = id,
        localFilePath = "$id.content",
        byteSize = 10L,
        mimeType = "application/pdf",
        fileName = "$id.pdf"
    )
