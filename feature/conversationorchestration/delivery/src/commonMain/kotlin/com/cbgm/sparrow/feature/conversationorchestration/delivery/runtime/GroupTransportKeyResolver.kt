package com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime

import com.cbgm.sparrow.core.packet.DeliveryReceiptPacket
import com.cbgm.sparrow.core.packet.GroupAvatarUpdatedPacket
import com.cbgm.sparrow.core.packet.GroupChatMessagePacket
import com.cbgm.sparrow.core.packet.GroupConversationDeletedPacket
import com.cbgm.sparrow.core.packet.GroupCreatedPacket
import com.cbgm.sparrow.core.packet.GroupDescriptionUpdatedPacket
import com.cbgm.sparrow.core.packet.GroupInviteDeclinedPacket
import com.cbgm.sparrow.core.packet.GroupInvitePacket
import com.cbgm.sparrow.core.packet.GroupJoinRequestPacket
import com.cbgm.sparrow.core.packet.GroupLeaveRequestPacket
import com.cbgm.sparrow.core.packet.GroupMemberActivatedPacket
import com.cbgm.sparrow.core.packet.GroupMemberActivationAcknowledgementPacket
import com.cbgm.sparrow.core.packet.GroupMemberPhoneNumberChangedPacket
import com.cbgm.sparrow.core.packet.GroupMemberRemovedPacket
import com.cbgm.sparrow.core.packet.GroupPinUpdatedPacket
import com.cbgm.sparrow.core.packet.GroupReadyAcknowledgementPacket
import com.cbgm.sparrow.core.packet.GroupTitleUpdatedPacket
import com.cbgm.sparrow.core.packet.GroupVerificationReceiptPacket
import com.cbgm.sparrow.core.packet.GroupVerificationSnapshotPacket
import com.cbgm.sparrow.core.packet.GroupVerificationSnapshotRequestPacket
import com.cbgm.sparrow.core.packet.ReadReceiptPacket
import com.cbgm.sparrow.core.packet.SparrowPacket
import com.cbgm.sparrow.feature.conversationorchestration.delivery.domain.usecase.FindGroupIdForMessageUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ResolveGroupTransportEncryptionPublicKeyUseCase

class GroupTransportKeyResolver(
    private val findGroupIdForMessage: FindGroupIdForMessageUseCase,
    private val resolveMemberEncryptionKey: ResolveGroupTransportEncryptionPublicKeyUseCase
) {
    suspend fun resolveEncryptionPublicKey(
        packet: SparrowPacket,
        contactId: String
    ): ByteArray? {
        require(contactId.isNotBlank()) { "Contact ID must not be blank" }
        val groupId = resolveGroupId(packet) ?: return null
        return resolveMemberEncryptionKey(
            groupId = groupId,
            contactId = contactId,
            useLatestMemberKey = packet is GroupMemberRemovedPacket &&
                packet.epoch > GroupMemberRemovedPacket.PENDING_INVITATION_EPOCH
        ).getOrThrow()
    }

    private suspend fun resolveGroupId(packet: SparrowPacket): String? =
        packet.groupIdOrNull()
            ?: packet.receiptMessageIdOrNull()?.let { messageId ->
                findGroupIdForMessage(messageId).getOrThrow()
            }

    private fun SparrowPacket.receiptMessageIdOrNull(): String? =
        when (this) {
            is DeliveryReceiptPacket -> messageId
            is ReadReceiptPacket -> messageId
            else -> null
        }

    private fun SparrowPacket.groupIdOrNull(): String? =
        when (this) {
            is GroupAvatarUpdatedPacket -> groupId
            is GroupDescriptionUpdatedPacket -> groupId
            is GroupTitleUpdatedPacket -> groupId
            is GroupChatMessagePacket -> groupId
            is GroupPinUpdatedPacket -> groupId
            is GroupConversationDeletedPacket -> groupId
            is GroupCreatedPacket -> groupId
            is GroupInvitePacket -> groupId
            is GroupJoinRequestPacket -> groupId
            is GroupInviteDeclinedPacket -> groupId
            is GroupLeaveRequestPacket -> groupId
            is GroupMemberPhoneNumberChangedPacket -> groupId
            is GroupMemberActivatedPacket -> groupId
            is GroupMemberActivationAcknowledgementPacket -> groupId
            is GroupMemberRemovedPacket -> groupId
            is GroupReadyAcknowledgementPacket -> groupId
            is GroupVerificationReceiptPacket -> groupId
            is GroupVerificationSnapshotRequestPacket -> groupId
            is GroupVerificationSnapshotPacket -> groupId
            else -> null
        }
}
