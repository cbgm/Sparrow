package com.cbgm.sparrow.feature.chats.domain.usecase.group

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveMessageAttachmentPartsUseCase
import com.cbgm.sparrow.feature.chats.domain.model.MessageHistoryCursor
import com.cbgm.sparrow.feature.chats.domain.model.group.GroupChatContext
import com.cbgm.sparrow.feature.chats.domain.model.group.GroupConversation
import com.cbgm.sparrow.feature.chats.domain.model.group.GroupPin
import com.cbgm.sparrow.feature.chats.domain.repository.group.GroupConversationReadRepository
import com.cbgm.sparrow.feature.chats.domain.repository.group.GroupPinReadRepository
import com.cbgm.sparrow.feature.contacts.domain.model.Contact
import com.cbgm.sparrow.feature.contacts.domain.usecase.ObserveContactsUseCase
import com.cbgm.sparrow.feature.membership.domain.model.GroupAdministrationState
import com.cbgm.sparrow.feature.membership.domain.usecase.ObserveGroupAdministrationUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ObserveGroupConversationMembershipUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

class ObserveGroupChatContextUseCase(
    private val conversationRepository: GroupConversationReadRepository,
    private val observeMessageAttachmentParts: ObserveMessageAttachmentPartsUseCase,
    private val observeGroupConversationMembership: ObserveGroupConversationMembershipUseCase,
    private val observeGroupAdministration: ObserveGroupAdministrationUseCase,
    private val observeContacts: ObserveContactsUseCase,
    private val pinRepository: GroupPinReadRepository
) {
    operator fun invoke(
        groupId: String,
        oldestCursor: MessageHistoryCursor? = null
    ): Flow<GroupChatContext> {
        val conversationFlow =
            conversationRepository
                .observe(
                    groupId = groupId,
                    attachmentParts = observeMessageAttachmentParts::invoke,
                    membership = observeGroupConversationMembership(groupId),
                    oldestCursor = oldestCursor
                )
                .map { conversation -> ConversationSnapshot(conversation = conversation) }
                .catch { error ->
                    SparrowLog.error("ObserveGroupChatContextUseCase", "Could not observe group conversation", error)
                    emit(ConversationSnapshot(conversation = null, error = error))
                }

        val contactsFlow: Flow<List<Contact>> =
            observeContacts()
                .onStart { emit(emptyList()) }
                .catch { error ->
                    SparrowLog.error("ObserveGroupChatContextUseCase", "Could not observe group contacts", error)
                    emit(emptyList())
                }

        val pinFlow: Flow<GroupPin?> =
            pinRepository
                .observe(groupId)
                .onStart { emit(null) }
                .catch { error ->
                    SparrowLog.error("ObserveGroupChatContextUseCase", "Could not observe group pin", error)
                    emit(null)
                }

        val metadataFlow =
            combine(
                observeGroupAdministration(groupId)
                    .onStart { emit(GroupAdministrationState()) },
                contactsFlow,
                pinFlow
            ) { administration, contacts, pin ->
                GroupChatMetadata(
                    administration = administration,
                    contacts = contacts,
                    pin = pin
                )
            }

        return combine(conversationFlow, metadataFlow) { conversation, metadata ->
            GroupChatContext(
                conversation = conversation.conversation,
                conversationError = conversation.error,
                administration = metadata.administration,
                contacts = metadata.contacts,
                pin = metadata.pin
            )
        }
    }

    private data class GroupChatMetadata(
        val administration: GroupAdministrationState,
        val contacts: List<Contact>,
        val pin: GroupPin?
    )

    private data class ConversationSnapshot(
        val conversation: GroupConversation?,
        val error: Throwable? = null
    )
}
