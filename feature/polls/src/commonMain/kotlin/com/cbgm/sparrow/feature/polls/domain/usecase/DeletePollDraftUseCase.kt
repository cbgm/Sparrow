package com.cbgm.sparrow.feature.polls.domain.usecase

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.media.domain.repository.MediaSelectionFileRepository
import com.cbgm.sparrow.feature.polls.domain.repository.PollDraftRepository

/** Removes a group's poll draft together with its picture copies: it was discarded, or the group deleted or left. */
class DeletePollDraftUseCase(
    private val drafts: PollDraftRepository,
    private val mediaFiles: MediaSelectionFileRepository
) {
    private val logger = SparrowLog.withTag("DeletePollDraftUseCase")

    suspend operator fun invoke(groupId: String): Result<Unit> =
        runCatching {
            val draft = drafts.find(groupId).getOrThrow() ?: return@runCatching
            drafts.delete(groupId).getOrThrow()
            for (path in draft.media.flatMap { listOfNotNull(it.localFilePath, it.thumbnailFilePath) }.distinct()) {
                // A copy that stays behind is removed by the startup clean-up a week later.
                mediaFiles.delete(path).onFailure { logger.error(it) { "Could not delete a poll draft picture" } }
            }
        }
}
