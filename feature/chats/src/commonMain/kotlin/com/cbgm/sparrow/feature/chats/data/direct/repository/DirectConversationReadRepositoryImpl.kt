package com.cbgm.sparrow.feature.chats.data.direct.repository

import com.cbgm.sparrow.core.base.messagepart.data.mapper.toMessagePart
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.util.logging.ChatOpenTrace
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.data.database.entity.MessageReactionEntity
import com.cbgm.sparrow.data.database.model.ConversationWithMessagesDto
import com.cbgm.sparrow.feature.chats.data.direct.datasource.DirectConversationDataSource
import com.cbgm.sparrow.feature.chats.data.direct.mapper.toDirectConversation
import com.cbgm.sparrow.feature.chats.data.direct.mapper.toNotesChat
import com.cbgm.sparrow.feature.chats.domain.model.MessageHistoryCursor
import com.cbgm.sparrow.feature.chats.domain.model.MessageHistoryPolicy
import com.cbgm.sparrow.feature.chats.domain.model.MessageReaction
import com.cbgm.sparrow.feature.chats.domain.model.direct.DirectConversation
import com.cbgm.sparrow.feature.chats.domain.model.notes.NotesChat
import com.cbgm.sparrow.feature.chats.domain.repository.direct.DirectConversationReadRepository
import com.cbgm.sparrow.feature.conversationorchestration.api.model.NotesConversation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlin.time.TimeSource

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
internal class DirectConversationReadRepositoryImpl(
    private val conversationDataSource: DirectConversationDataSource
) : DirectConversationReadRepository {
    override fun observe(
        conversationId: String,
        attachmentParts: (messageIds: List<String>) -> Flow<Map<String, List<MessagePart>>>,
        oldestCursor: MessageHistoryCursor?
    ): Flow<DirectConversation?> =
        observeConversation(conversationId, DIRECT_CONVERSATION_TYPE, attachmentParts, oldestCursor) { snapshot ->
            snapshot.conversation.toDirectConversation(
                partsByMessageId = snapshot.partsByMessageId,
                reactionsByMessageId = snapshot.reactionsByMessageId
            )
        }

    override fun observeNotes(
        attachmentParts: (messageIds: List<String>) -> Flow<Map<String, List<MessagePart>>>,
        oldestCursor: MessageHistoryCursor?
    ): Flow<NotesChat?> =
        observeConversation(NotesConversation.ID, NOTES_CONVERSATION_TYPE, attachmentParts, oldestCursor) { snapshot ->
            snapshot.conversation.toNotesChat(partsByMessageId = snapshot.partsByMessageId)
        }

    /** The messages of one conversation of [type] with their parts and reactions, mapped by [toDomain]. */
    private fun <T : Any> observeConversation(
        conversationId: String,
        type: String,
        attachmentParts: (messageIds: List<String>) -> Flow<Map<String, List<MessagePart>>>,
        oldestCursor: MessageHistoryCursor?,
        toDomain: (DirectConversationSnapshotDto) -> T
    ): Flow<T?> = flow {
        coroutineScope {
            val messages =
                oldestCursor?.let { cursor ->
                    conversationDataSource.observeMessagesFromCursor(
                        conversationId = conversationId,
                        fromTimestamp = cursor.createdAtEpochMilliseconds,
                        fromMessageId = cursor.messageId
                    )
                } ?: conversationDataSource.observeRecentMessages(conversationId, MessageHistoryPolicy.PAGE_SIZE)
            val tracedMessages = messages.onEach { loaded ->
                ChatOpenTrace.event("direct Room messages emitted count=${loaded.size}")
            }

            val sharedMessages = tracedMessages.shareIn(
                scope = this,
                started = SharingStarted.Eagerly,
                replay = 1
            )

            val messageIds = sharedMessages.map { loaded -> loaded.map { it.id } }.distinctUntilChanged()
            val attachments = messageIds.flatMapLatest { ids ->
                attachmentParts(ids)
            }
            val textParts = messageIds.flatMapLatest { ids ->
                conversationDataSource.observeTextPartsByMessageIds(ids)
            }
            val reactions = observeReactions(conversationId, oldestCursor)

            combine(
                conversationDataSource.observeConversationById(conversationId),
                sharedMessages,
                attachments,
                textParts,
                reactions
            ) { conversation, loadedMessages, attachmentsByMessageId, loadedTextParts, loadedReactions ->
                conversation?.let {
                    val parts =
                        attachmentsByMessageId
                            .mapValues { (_, values) -> values.toMutableList() }
                            .toMutableMap()
                    loadedTextParts.forEach { (messageId, textParts) ->
                        parts.getOrPut(messageId) { mutableListOf() }
                            .addAll(0, textParts.map { part -> part.toMessagePart() })
                    }
                    DirectConversationSnapshotDto(
                        conversation = ConversationWithMessagesDto(it, loadedMessages),
                        partsByMessageId = parts,
                        reactionsByMessageId = loadedReactions.toDomainReactionsByMessageId()
                    )
                }
            }.onEach { result ->
                ChatOpenTrace.event("direct repo snapshot ready count=${result?.conversation?.messages?.size ?: 0}")
            }.map { result ->
                val mappingStarted = TimeSource.Monotonic.markNow()
                val mapped = result
                    ?.takeIf { it.conversation.conversation.type == type }
                    ?.let(toDomain)
                ChatOpenTrace.event(
                    "direct repo domain mapping completed duration=${mappingStarted.elapsedNow().inWholeMilliseconds}ms found=${mapped != null}"
                )
                mapped
            }.onStart {
                ChatOpenTrace.event("direct repo subscribed")
            }.collect { emit(it) }
        }
    }

    override suspend fun findContactId(conversationId: String): Result<String?> =
        safeSuspendCall {
            val conversation =
                conversationDataSource.findConversationById(conversationId) ?: return@safeSuspendCall null
            check(conversation.type == DIRECT_CONVERSATION_TYPE) { "Conversation is not direct" }
            requireNotNull(conversation.contactId) { "Direct conversation has no contact" }
        }

    override suspend fun findConversationId(contactId: String): Result<String?> =
        safeSuspendCall {
            conversationDataSource
                .findConversationByContactId(contactId)
                ?.takeIf { conversation -> conversation.type == DIRECT_CONVERSATION_TYPE }
                ?.id
        }

    private fun observeReactions(
        conversationId: String,
        oldestCursor: MessageHistoryCursor?
    ): Flow<List<MessageReactionEntity>> =
        oldestCursor?.let { cursor ->
            conversationDataSource.observeReactionsFromCursor(
                conversationId = conversationId,
                fromTimestamp = cursor.createdAtEpochMilliseconds,
                fromMessageId = cursor.messageId
            )
        } ?: conversationDataSource.observeRecentReactions(
            conversationId = conversationId,
            messageLimit = MessageHistoryPolicy.PAGE_SIZE
        )

    private fun List<MessageReactionEntity>.toDomainReactionsByMessageId(): Map<String, List<MessageReaction>> =
        groupBy(MessageReactionEntity::messageId)
            .mapValues { (_, values) ->
                values.map { reaction ->
                    MessageReaction(
                        emoji = reaction.emoji,
                        isMine = reaction.reactorId == MessageReactionEntity.LOCAL_REACTOR_ID,
                        reactorContactId =
                            reaction.reactorId.takeUnless {
                                it == MessageReactionEntity.LOCAL_REACTOR_ID
                            }
                    )
                }
            }

    private data class DirectConversationSnapshotDto(
        val conversation: ConversationWithMessagesDto,
        val partsByMessageId: Map<String, List<MessagePart>>,
        val reactionsByMessageId: Map<String, List<MessageReaction>>
    )

    private companion object {
        const val DIRECT_CONVERSATION_TYPE = "DIRECT"
        const val NOTES_CONVERSATION_TYPE = "NOTES"
    }
}
