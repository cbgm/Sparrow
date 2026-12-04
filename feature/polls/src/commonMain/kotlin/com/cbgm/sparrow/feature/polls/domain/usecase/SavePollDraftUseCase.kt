package com.cbgm.sparrow.feature.polls.domain.usecase

import com.cbgm.sparrow.feature.polls.domain.model.PollDraft
import com.cbgm.sparrow.feature.polls.domain.repository.PollDraftRepository

/** Keeps the poll being created; an empty one removes the draft. The picture copies stay either way. */
class SavePollDraftUseCase(
    private val drafts: PollDraftRepository
) {
    suspend operator fun invoke(draft: PollDraft): Result<Unit> =
        if (draft.isEmpty) drafts.delete(draft.groupId) else drafts.save(draft)
}
