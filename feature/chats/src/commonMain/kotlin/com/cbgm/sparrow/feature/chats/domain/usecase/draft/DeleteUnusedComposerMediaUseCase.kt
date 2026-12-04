package com.cbgm.sparrow.feature.chats.domain.usecase.draft

import com.cbgm.sparrow.feature.chats.domain.repository.draft.ConversationDraftRepository
import com.cbgm.sparrow.feature.media.domain.repository.MediaSelectionFileRepository

/**
 * Runs once per app start: drops the drafts of conversations that are gone, then the attachment copies nothing uses
 * any more (left after the app was closed while picking or sending). Copies a draft still uses always stay.
 */
class DeleteUnusedComposerMediaUseCase(
    private val drafts: ConversationDraftRepository,
    private val mediaFiles: MediaSelectionFileRepository
) {
    suspend operator fun invoke(): Result<Unit> =
        runCatching {
            drafts.deleteWithoutConversation().getOrThrow()
            mediaFiles.deleteStale(keepPaths = drafts.findMediaFilePaths().getOrThrow()).getOrThrow()
        }
}
