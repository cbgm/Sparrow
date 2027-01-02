package com.cbgm.sparrow.feature.chats.domain.usecase.draft

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.chats.domain.repository.draft.ConversationDraftRepository
import com.cbgm.sparrow.feature.media.domain.usecase.DeleteStaleMediaSelectionFilesUseCase
import com.cbgm.sparrow.feature.polls.domain.usecase.FindKeptPollDraftMediaUseCase

/**
 * Runs once per app start: drops the drafts (text and poll) of conversations that are gone, then the attachment copies
 * nothing uses any more (left after the app was closed while picking or sending). Copies a draft still uses always stay.
 */
class DeleteUnusedComposerMediaUseCase(
    private val drafts: ConversationDraftRepository,
    private val deleteStaleMediaSelectionFiles: DeleteStaleMediaSelectionFilesUseCase,
    private val findKeptPollDraftMedia: FindKeptPollDraftMediaUseCase
) {
    suspend operator fun invoke(): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            drafts.deleteWithoutConversation().getOrThrow()
            val kept = drafts.findMediaFilePaths().getOrThrow() + findKeptPollDraftMedia().getOrThrow()
            deleteStaleMediaSelectionFiles(keepPaths = kept).getOrThrow()
        }
}
