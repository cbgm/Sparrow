package com.cbgm.sparrow.feature.chats.data.draft.repository

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.chats.data.draft.datasource.ConversationDraftDataSource
import com.cbgm.sparrow.feature.chats.data.draft.mapper.toDomain
import com.cbgm.sparrow.feature.chats.data.draft.mapper.toEntity
import com.cbgm.sparrow.feature.chats.data.draft.mapper.toMediaEntities
import com.cbgm.sparrow.feature.chats.domain.model.draft.ConversationDraft
import com.cbgm.sparrow.feature.chats.domain.repository.draft.ConversationDraftRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ConversationDraftRepositoryImpl internal constructor(
    private val dataSource: ConversationDraftDataSource
) : ConversationDraftRepository {
    // Deleted or left chats, until they are opened again.
    private val discarded = mutableSetOf<String>()
    private val lock = Mutex()

    override suspend fun find(conversationId: String): Result<ConversationDraft?> =
        safeSuspendCall {
            lock.withLock { discarded.remove(conversationId) }
            dataSource.find(conversationId)?.let { (draft, media) -> draft.toDomain(media) }
        }

    override suspend fun save(draft: ConversationDraft): Result<Unit> =
        safeSuspendCall {
            lock.withLock {
                if (draft.conversationId !in discarded) {
                    dataSource.replace(draft.toEntity(SystemClock.nowEpochMilliseconds()), draft.toMediaEntities())
                }
            }
        }

    override suspend fun delete(conversationId: String): Result<Unit> =
        safeSuspendCall { dataSource.delete(conversationId) }

    override suspend fun discard(conversationId: String): Result<Unit> =
        safeSuspendCall {
            lock.withLock {
                discarded += conversationId
                dataSource.delete(conversationId)
            }
        }

    override suspend fun deleteWithoutConversation(): Result<Unit> =
        safeSuspendCall { dataSource.deleteWithoutConversation() }

    override suspend fun findMediaFilePaths(): Result<Set<String>> =
        safeSuspendCall { dataSource.findMediaFilePaths().toSet() }
}
