package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.command

import com.cbgm.sparrow.core.packet.ChatMessagePacket
import com.cbgm.sparrow.core.packet.ContactInviteAcceptedPacket
import com.cbgm.sparrow.core.packet.ContactInviteDeclinedPacket
import com.cbgm.sparrow.core.packet.ContactInvitePacket
import com.cbgm.sparrow.core.packet.ContactReadyPacket
import com.cbgm.sparrow.core.packet.DirectChatAuthorizationRevokedPacket
import com.cbgm.sparrow.core.packet.GroupAvatarUpdatedPacket
import com.cbgm.sparrow.core.packet.GroupChatMessagePacket
import com.cbgm.sparrow.core.packet.GroupDescriptionUpdatedPacket
import com.cbgm.sparrow.core.packet.GroupPinUpdatedPacket
import com.cbgm.sparrow.core.packet.GroupTitleUpdatedPacket
import com.cbgm.sparrow.core.packet.GroupVerificationReceiptPacket
import com.cbgm.sparrow.core.packet.GroupVerificationSnapshotPacket
import com.cbgm.sparrow.core.packet.GroupVerificationSnapshotRequestPacket
import com.cbgm.sparrow.core.packet.IdentityAcknowledgementPacket
import com.cbgm.sparrow.core.packet.IdentityPacket
import com.cbgm.sparrow.core.packet.IncomingPacketContext
import com.cbgm.sparrow.core.packet.PhoneNumberChangedPacket
import com.cbgm.sparrow.core.packet.SparrowPacket
import com.cbgm.sparrow.core.packet.message.MessageOperation
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowCommand
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.model.OperationConversation
import com.cbgm.sparrow.feature.membership.domain.model.GroupConversationDeletion
import com.cbgm.sparrow.feature.membership.domain.model.GroupInvite
import com.cbgm.sparrow.feature.membership.domain.model.GroupInviteDecline
import com.cbgm.sparrow.feature.membership.domain.model.GroupInviteReceipt
import com.cbgm.sparrow.feature.membership.domain.model.GroupJoinRequest
import com.cbgm.sparrow.feature.membership.domain.model.GroupLeaveRequest
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberActivation
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberActivationAcknowledgement
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberPhoneNumberChange
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemoval
import com.cbgm.sparrow.feature.membership.domain.model.GroupReadyAcknowledgement
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcome

/**
 * Every incoming packet job orchestration starts internally, from a runtime observer or another workflow.
 * Submit one with `engine.run(command)`; the engine finds the workflow that handles it.
 */
sealed interface IncomingCommand : WorkflowCommand {
    /** A decoded packet from [contactId] whose conversation is not known yet. */
    data class RouteIncomingPacket(
        val contactId: String,
        val packet: SparrowPacket,
        val encodedTransportPayload: String,
        val transportMode: String,
        val receivedAtEpochMilliseconds: Long
    ) : IncomingCommand

    /** A contact edited, deleted, reacted to or voted on a message in [conversationId]. */
    data class ApplyRemoteMessageOperation(
        val conversationId: String,
        val senderContactId: String,
        val operation: MessageOperation,
        val conversation: OperationConversation,
        val sentAtEpochMilliseconds: Long
    ) : IncomingCommand

    /** The message [messageId] was stored; operations that arrived before it can be applied now. */
    data class ApplyParkedMessageOperations(
        val messageId: String
    ) : IncomingCommand

    /** A manual identity exchange with the contact just became mutual. */
    data class CompleteManualIdentity(
        val contactId: String
    ) : IncomingCommand

    /** Applies a received [DirectChatAuthorizationRevokedPacket]; started by the packet dispatchers. */
    data class ReceiveAuthorizationRevoked(
        val context: IncomingPacketContext,
        val packet: DirectChatAuthorizationRevokedPacket
    ) : IncomingCommand

    /** Applies a received [ContactInvitePacket]; started by the packet dispatchers. */
    data class ReceiveContactInvite(
        val context: IncomingPacketContext,
        val packet: ContactInvitePacket
    ) : IncomingCommand

    /** Applies a received [ContactInviteAcceptedPacket]; started by the packet dispatchers. */
    data class ReceiveContactInviteAccepted(
        val context: IncomingPacketContext,
        val packet: ContactInviteAcceptedPacket
    ) : IncomingCommand

    /** Applies a received [ContactInviteDeclinedPacket]; started by the packet dispatchers. */
    data class ReceiveContactInviteDeclined(
        val context: IncomingPacketContext,
        val packet: ContactInviteDeclinedPacket
    ) : IncomingCommand

    /** Applies a received [ContactReadyPacket]; started by the packet dispatchers. */
    data class ReceiveContactReady(
        val context: IncomingPacketContext,
        val packet: ContactReadyPacket
    ) : IncomingCommand

    /** A contact of a direct chat told its new number; started by the router after the chat's authorization. */
    data class ReceivePhoneNumberChange(
        val context: IncomingPacketContext,
        val packet: PhoneNumberChangedPacket
    ) : IncomingCommand

    /** Applies a received [ChatMessagePacket]; started by the packet dispatchers. */
    data class ReceiveDirectMessage(
        val context: IncomingPacketContext,
        val packet: ChatMessagePacket
    ) : IncomingCommand

    /** Applies a received [GroupMemberActivationAcknowledgement]; started by the packet dispatchers. */
    data class ReceiveGroupActivationAcknowledgement(
        val context: IncomingPacketContext,
        val acknowledgement: GroupMemberActivationAcknowledgement
    ) : IncomingCommand

    /** Applies a received [GroupAvatarUpdatedPacket]; started by the packet dispatchers. */
    data class ReceiveGroupAvatar(
        val context: IncomingPacketContext,
        val packet: GroupAvatarUpdatedPacket
    ) : IncomingCommand

    /** Applies a received [GroupConversationDeletion]; started by the packet dispatchers. */
    data class ReceiveGroupDeletion(
        val context: IncomingPacketContext,
        val deletion: GroupConversationDeletion
    ) : IncomingCommand

    /** Applies a received [GroupDescriptionUpdatedPacket]; started by the packet dispatchers. */
    data class ReceiveGroupDescription(
        val context: IncomingPacketContext,
        val packet: GroupDescriptionUpdatedPacket
    ) : IncomingCommand

    /** Applies a received group invite; started by the packet dispatchers. */
    data class ReceiveGroupInvite(
        val context: IncomingPacketContext,
        val invite: GroupInvite
    ) : IncomingCommand

    /** Applies a received decline of a group invite; started by the packet dispatchers. */
    data class ReceiveGroupInviteDecline(
        val context: IncomingPacketContext,
        val decline: GroupInviteDecline
    ) : IncomingCommand

    /** Applies a received receipt of a group invite; started by the packet dispatchers. */
    data class ReceiveGroupInviteReceipt(
        val context: IncomingPacketContext,
        val receipt: GroupInviteReceipt
    ) : IncomingCommand

    /** Applies a received group join request; started by the packet dispatchers. */
    data class ReceiveGroupJoinRequest(
        val context: IncomingPacketContext,
        val joinRequest: GroupJoinRequest
    ) : IncomingCommand

    /** Applies a received [GroupLeaveRequest]; started by the packet dispatchers. */
    data class ReceiveGroupLeaveRequest(
        val context: IncomingPacketContext,
        val leaveRequest: GroupLeaveRequest
    ) : IncomingCommand

    /** Applies a received [GroupMemberPhoneNumberChange]; started by the packet dispatchers. */
    data class ReceiveGroupMemberPhoneNumber(
        val context: IncomingPacketContext,
        val phoneNumberChange: GroupMemberPhoneNumberChange
    ) : IncomingCommand

    /** Applies a received [GroupMemberActivation]; started by the packet dispatchers. */
    data class ReceiveGroupMemberActivation(
        val context: IncomingPacketContext,
        val activation: GroupMemberActivation
    ) : IncomingCommand

    /** Applies a received [GroupMemberRemoval]; started by the packet dispatchers. */
    data class ReceiveGroupMemberRemoval(
        val context: IncomingPacketContext,
        val removal: GroupMemberRemoval
    ) : IncomingCommand

    /** Applies a received [GroupChatMessagePacket]; started by the packet dispatchers. */
    data class ReceiveGroupMessage(
        val context: IncomingPacketContext,
        val packet: GroupChatMessagePacket
    ) : IncomingCommand

    /** Applies a received [GroupPinUpdatedPacket]; started by the packet dispatchers. */
    data class ReceiveGroupPin(
        val context: IncomingPacketContext,
        val packet: GroupPinUpdatedPacket
    ) : IncomingCommand

    /** Applies a received [GroupReadyAcknowledgement]; started by the packet dispatchers. */
    data class ReceiveGroupReadyAcknowledgement(
        val context: IncomingPacketContext,
        val acknowledgement: GroupReadyAcknowledgement
    ) : IncomingCommand

    /** Applies a received [GroupTitleUpdatedPacket]; started by the packet dispatchers. */
    data class ReceiveGroupTitle(
        val context: IncomingPacketContext,
        val packet: GroupTitleUpdatedPacket
    ) : IncomingCommand

    /** Applies a received [GroupWelcome]; started by the packet dispatchers. */
    data class ReceiveGroupWelcome(
        val context: IncomingPacketContext,
        val groupWelcome: GroupWelcome
    ) : IncomingCommand

    /** Applies a received [IdentityAcknowledgementPacket]; started by the packet dispatchers. */
    data class ReceiveIdentityAcknowledgement(
        val context: IncomingPacketContext,
        val packet: IdentityAcknowledgementPacket
    ) : IncomingCommand

    /** Applies a received [IdentityPacket]; started by the packet dispatchers. */
    data class ReceiveManualIdentity(
        val context: IncomingPacketContext,
        val packet: IdentityPacket
    ) : IncomingCommand

    /** Applies a received [GroupVerificationReceiptPacket]; started by the packet dispatchers. */
    data class ReceiveVerificationReceipt(
        val context: IncomingPacketContext,
        val packet: GroupVerificationReceiptPacket
    ) : IncomingCommand

    /** Applies a received [GroupVerificationSnapshotPacket]; started by the packet dispatchers. */
    data class ReceiveVerificationSnapshot(
        val context: IncomingPacketContext,
        val packet: GroupVerificationSnapshotPacket
    ) : IncomingCommand

    /** Applies a received [GroupVerificationSnapshotRequestPacket]; started by the packet dispatchers. */
    data class ReceiveVerificationSnapshotRequest(
        val context: IncomingPacketContext,
        val packet: GroupVerificationSnapshotRequestPacket
    ) : IncomingCommand
}
