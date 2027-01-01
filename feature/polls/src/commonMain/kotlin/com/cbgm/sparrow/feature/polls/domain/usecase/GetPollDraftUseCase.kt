package com.cbgm.sparrow.feature.polls.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.media.domain.model.VisualMediaSelection
import com.cbgm.sparrow.feature.media.domain.usecase.MediaSelectionFileExistsUseCase
import com.cbgm.sparrow.feature.polls.domain.model.RestoredPollDraft
import com.cbgm.sparrow.feature.polls.domain.repository.PollDraftRepository

/**
 * Opens a group's poll draft again. A picture whose private copy is gone (app storage cleared) is left out of the
 * draft for good and counted; a missing preview only drops the preview.
 */
class GetPollDraftUseCase(
    private val drafts: PollDraftRepository,
    private val mediaSelectionFileExists: MediaSelectionFileExistsUseCase
) {
    suspend operator fun invoke(groupId: String): Result<RestoredPollDraft?> =
        safeSuspendCall(logFailure = false) {
            val draft = drafts.find(groupId).getOrThrow() ?: return@safeSuspendCall null
            val available = draft.media.mapNotNull { item -> item.availableOrNull() }
            val restored = draft.copy(media = available)
            if (restored != draft) {
                if (restored.isEmpty) drafts.delete(groupId).getOrThrow() else drafts.save(restored).getOrThrow()
            }
            RestoredPollDraft(draft = restored, missingPictureCount = draft.media.size - available.size)
        }

    private suspend fun VisualMediaSelection.availableOrNull(): VisualMediaSelection? {
        if (!mediaSelectionFileExists(localFilePath).getOrDefault(false)) return null
        val thumbnail = thumbnailFilePath ?: return this
        return if (mediaSelectionFileExists(thumbnail).getOrDefault(false)) this else copy(thumbnailFilePath = null)
    }
}
