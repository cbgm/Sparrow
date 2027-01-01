package com.cbgm.sparrow.feature.polls.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.polls.domain.repository.PollDraftRepository

/** For the startup clean-up: drops the poll drafts of groups that are gone and names the copies the others use. */
class FindKeptPollDraftMediaUseCase(
    private val drafts: PollDraftRepository
) {
    suspend operator fun invoke(): Result<Set<String>> =
        safeSuspendCall(logFailure = false) {
            drafts.deleteWithoutGroup().getOrThrow()
            drafts.findMediaFilePaths().getOrThrow()
        }
}
