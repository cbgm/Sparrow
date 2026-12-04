package com.cbgm.sparrow.feature.polls.domain.usecase

import com.cbgm.sparrow.feature.media.domain.model.MediaContentType
import com.cbgm.sparrow.feature.media.domain.model.MediaSource
import com.cbgm.sparrow.feature.media.domain.model.StoredMediaSelectionPaths
import com.cbgm.sparrow.feature.media.domain.model.VisualMediaSelection
import com.cbgm.sparrow.feature.media.domain.repository.MediaSelectionFileRepository
import com.cbgm.sparrow.feature.polls.domain.model.PollDraft
import com.cbgm.sparrow.feature.polls.domain.repository.PollDraftRepository

internal class FakePollDraftRepository(
    vararg drafts: PollDraft
) : PollDraftRepository {
    val drafts = drafts.associateBy(PollDraft::groupId).toMutableMap()
    var deletedWithoutGroup = false

    override suspend fun find(groupId: String): Result<PollDraft?> = Result.success(drafts[groupId])

    override suspend fun save(draft: PollDraft): Result<Unit> {
        drafts[draft.groupId] = draft
        return Result.success(Unit)
    }

    override suspend fun delete(groupId: String): Result<Unit> {
        drafts.remove(groupId)
        return Result.success(Unit)
    }

    override suspend fun deleteWithoutGroup(): Result<Unit> {
        deletedWithoutGroup = true
        return Result.success(Unit)
    }

    override suspend fun findMediaFilePaths(): Result<Set<String>> =
        Result.success(drafts.values.flatMap { draft -> draft.media.flatMap { listOfNotNull(it.localFilePath, it.thumbnailFilePath) } }.toSet())
}

internal class FakeMediaSelectionFileRepository(
    vararg existing: String
) : MediaSelectionFileRepository {
    val files = existing.toMutableSet()

    override suspend fun save(id: String, bytes: ByteArray, previewBytes: ByteArray?): Result<StoredMediaSelectionPaths> =
        error("Not used")

    override suspend fun read(localFilePath: String): Result<ByteArray> = error("Not used")

    override suspend fun delete(localFilePath: String): Result<Unit> {
        files.remove(localFilePath)
        return Result.success(Unit)
    }

    override suspend fun exists(localFilePath: String): Result<Boolean> = Result.success(localFilePath in files)

    override suspend fun deleteStale(keepPaths: Set<String>): Result<Unit> = error("Not used")
}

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

internal fun pollDraft(
    question: String = "Where do we eat on Saturday?",
    options: List<String> = listOf("Mountain hut", "Pizza"),
    media: List<VisualMediaSelection> = emptyList()
) = PollDraft(
    groupId = "group",
    question = question,
    description = "",
    options = options,
    media = media,
    expiryEnabled = true,
    expiryMinutes = "60",
    allowMultipleSelection = true,
    allowVoteChange = false,
    isAnonymous = true
)
