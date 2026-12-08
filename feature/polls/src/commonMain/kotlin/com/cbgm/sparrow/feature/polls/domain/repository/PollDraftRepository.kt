package com.cbgm.sparrow.feature.polls.domain.repository

import com.cbgm.sparrow.feature.polls.domain.model.PollDraft

interface PollDraftRepository {
    suspend fun find(groupId: String): Result<PollDraft?>

    suspend fun save(draft: PollDraft): Result<Unit>

    suspend fun delete(groupId: String): Result<Unit>

    /** Removes the drafts of groups that no longer exist. */
    suspend fun deleteWithoutGroup(): Result<Unit>

    /** The private copies all poll drafts still use. */
    suspend fun findMediaFilePaths(): Result<Set<String>>
}
