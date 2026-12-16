package com.cbgm.sparrow.feature.chats.domain.usecase.group

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveMessageAttachmentPartsUseCase
import com.cbgm.sparrow.feature.avatar.domain.usecase.ObserveGroupAvatarMetadataUseCase
import com.cbgm.sparrow.feature.chats.domain.model.group.GroupDetailsContext
import com.cbgm.sparrow.feature.chats.domain.model.group.GroupVerificationState
import com.cbgm.sparrow.feature.chats.domain.repository.group.GroupConversationReadRepository
import com.cbgm.sparrow.feature.chats.domain.repository.group.GroupDescriptionReadRepository
import com.cbgm.sparrow.feature.chats.domain.repository.group.GroupVerificationReadRepository
import com.cbgm.sparrow.feature.contacts.domain.usecase.ObserveContactsUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ObserveGroupAdministrationUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ObserveGroupConversationMembershipUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart

class ObserveGroupDetailsContextUseCase(
    private val verificationRepository: GroupVerificationReadRepository,
    private val observeGroupAdministration: ObserveGroupAdministrationUseCase,
    private val conversationRepository: GroupConversationReadRepository,
    private val observeMessageAttachmentParts: ObserveMessageAttachmentPartsUseCase,
    private val observeGroupConversationMembership: ObserveGroupConversationMembershipUseCase,
    private val observeGroupAvatarMetadata: ObserveGroupAvatarMetadataUseCase,
    private val descriptionRepository: GroupDescriptionReadRepository,
    private val observeContacts: ObserveContactsUseCase,
    private val observeVerificationContext: ObserveGroupVerificationContextUseCase
) {
    operator fun invoke(groupId: String): Flow<GroupDetailsContext> {
        val verificationFlow =
            combine(
                verificationRepository.observePairs(groupId),
                observeContacts(),
                observeVerificationContext(groupId)
            ) { pairs, contacts, context ->
                val ownerDisplayName =
                    context.ownerContactId
                        ?.let { ownerId -> contacts.firstOrNull { contact -> contact.id == ownerId } }
                        ?.displayName
                        ?.takeIf(String::isNotBlank)
                        .orEmpty()
                GroupVerificationState(
                    context = context,
                    ownerDisplayName = ownerDisplayName,
                    pairs = pairs
                )
            }

        return combine(
            verificationFlow,
            observeGroupAdministration(groupId),
            conversationRepository
                .observe(groupId, observeMessageAttachmentParts::invoke, observeGroupConversationMembership(groupId))
                .onStart { emit(null) }
                .catch { error ->
                    SparrowLog.error("ObserveGroupDetailsContextUseCase", "Could not observe group details", error)
                    emit(null)
                },
            observeGroupAvatarMetadata(groupId),
            descriptionRepository.observe(groupId)
        ) { verification, administration, conversation, avatarMetadata, description ->
            GroupDetailsContext(
                verification = verification,
                administration = administration,
                conversation = conversation,
                avatarMetadata = avatarMetadata,
                description = description
            )
        }
    }
}
