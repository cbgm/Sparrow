package com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.outbox

import com.cbgm.sparrow.feature.contacts.domain.usecase.ResolveContactBootstrapRoutingIdUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ResolveContactInvitationRoutingIdUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ResolveContactTransportRoutingIdUseCase
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.routing.GroupRoutingResolver
import com.cbgm.sparrow.protocol.packet.ContactInviteAcceptedPacket
import com.cbgm.sparrow.protocol.packet.ContactInviteDeclinedPacket
import com.cbgm.sparrow.protocol.packet.ContactInvitePacket
import com.cbgm.sparrow.protocol.packet.DeliveryReceiptPacket
import com.cbgm.sparrow.protocol.packet.GroupAvatarUpdatedPacket
import com.cbgm.sparrow.protocol.packet.GroupChatMessagePacket
import com.cbgm.sparrow.protocol.packet.GroupConversationDeletedPacket
import com.cbgm.sparrow.protocol.packet.GroupCreatedPacket
import com.cbgm.sparrow.protocol.packet.GroupDescriptionUpdatedPacket
import com.cbgm.sparrow.protocol.packet.GroupInviteDeclinedPacket
import com.cbgm.sparrow.protocol.packet.GroupInvitePacket
import com.cbgm.sparrow.protocol.packet.GroupInviteReceivedPacket
import com.cbgm.sparrow.protocol.packet.GroupJoinRequestPacket
import com.cbgm.sparrow.protocol.packet.GroupLeaveRequestPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberActivatedPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberActivationAcknowledgementPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberPhoneNumberChangedPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberRemovedPacket
import com.cbgm.sparrow.protocol.packet.GroupPinUpdatedPacket
import com.cbgm.sparrow.protocol.packet.GroupReadyAcknowledgementPacket
import com.cbgm.sparrow.protocol.packet.GroupTitleUpdatedPacket
import com.cbgm.sparrow.protocol.packet.GroupVerificationReceiptPacket
import com.cbgm.sparrow.protocol.packet.GroupVerificationSnapshotPacket
import com.cbgm.sparrow.protocol.packet.GroupVerificationSnapshotRequestPacket
import com.cbgm.sparrow.protocol.packet.ReadReceiptPacket
import com.cbgm.sparrow.protocol.packet.SparrowPacket

class OutgoingRecipientRoutingResolver(
    private val resolveContactRoutingId: ResolveContactTransportRoutingIdUseCase,
    private val resolveContactBootstrapRoutingId: ResolveContactBootstrapRoutingIdUseCase,
    private val resolveContactInvitationRoutingId: ResolveContactInvitationRoutingIdUseCase,
    private val groupRoutingResolver: GroupRoutingResolver
) {
    suspend fun resolve(
        contactId: String,
        packet: SparrowPacket
    ): String =
        when (packet) {
            is ContactInvitePacket,
            is ContactInviteAcceptedPacket,
            is ContactInviteDeclinedPacket ->
                resolveContactInvitationRoutingId(contactId).getOrThrow()

            is GroupInvitePacket,
            is GroupInviteReceivedPacket,
            is GroupJoinRequestPacket,
            is GroupInviteDeclinedPacket ->
                resolveContactBootstrapRoutingId(contactId).getOrThrow()

            is GroupConversationDeletedPacket -> resolveGroupDeletion(packet, contactId)

            is GroupMemberRemovedPacket -> resolveMemberRemoval(packet, contactId)

            is DeliveryReceiptPacket -> resolveReceipt(packet.messageId, contactId)
            is ReadReceiptPacket -> resolveReceipt(packet.messageId, contactId)

            else ->
                packet.groupIdForRouting()
                    ?.let { groupId -> groupRoutingResolver.resolve(groupId, contactId) }
                    ?: resolveContactRoutingId(contactId).getOrThrow()
        }

    private suspend fun resolveGroupDeletion(
        packet: GroupConversationDeletedPacket,
        contactId: String
    ): String =
        if (packet.epoch == GroupConversationDeletedPacket.PENDING_GROUP_EPOCH) {
            resolveContactBootstrapRoutingId(contactId).getOrThrow()
        } else {
            groupRoutingResolver.resolve(packet.groupId, contactId)
        }

    private suspend fun resolveMemberRemoval(
        packet: GroupMemberRemovedPacket,
        contactId: String
    ): String =
        if (packet.epoch == GroupMemberRemovedPacket.PENDING_INVITATION_EPOCH) {
            resolveContactBootstrapRoutingId(contactId).getOrThrow()
        } else {
            groupRoutingResolver
                .resolveRemovedMember(packet.removedMemberSigningPublicKey)
        }

    private suspend fun resolveReceipt(
        messageId: String,
        contactId: String
    ): String =
        groupRoutingResolver
            .resolveForMessage(messageId, contactId)
            ?: resolveContactRoutingId(contactId).getOrThrow()

    private fun SparrowPacket.groupIdForRouting(): String? =
        when (this) {
            is GroupAvatarUpdatedPacket -> groupId
            is GroupDescriptionUpdatedPacket -> groupId
            is GroupTitleUpdatedPacket -> groupId
            is GroupChatMessagePacket -> groupId
            is GroupPinUpdatedPacket -> groupId
            is GroupCreatedPacket -> groupId
            is GroupLeaveRequestPacket -> groupId
            is GroupMemberPhoneNumberChangedPacket -> groupId
            is GroupMemberActivatedPacket -> groupId
            is GroupMemberActivationAcknowledgementPacket -> groupId
            is GroupReadyAcknowledgementPacket -> groupId
            is GroupVerificationReceiptPacket -> groupId
            is GroupVerificationSnapshotRequestPacket -> groupId
            is GroupVerificationSnapshotPacket -> groupId
            else -> null
        }
}
