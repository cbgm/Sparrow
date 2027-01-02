package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.rule

import com.cbgm.sparrow.core.packet.ContactInviteAcceptedPacket
import com.cbgm.sparrow.core.packet.ContactInviteDeclinedPacket
import com.cbgm.sparrow.core.packet.ContactInvitePacket
import com.cbgm.sparrow.core.packet.ContactReadyPacket
import com.cbgm.sparrow.core.packet.DirectChatAuthorizationRevokedPacket
import com.cbgm.sparrow.core.packet.GroupAvatarUpdatedPacket
import com.cbgm.sparrow.core.packet.GroupChatMessagePacket
import com.cbgm.sparrow.core.packet.GroupConversationDeletedPacket
import com.cbgm.sparrow.core.packet.GroupCreatedPacket
import com.cbgm.sparrow.core.packet.GroupDescriptionUpdatedPacket
import com.cbgm.sparrow.core.packet.GroupInviteDeclinedPacket
import com.cbgm.sparrow.core.packet.GroupInvitePacket
import com.cbgm.sparrow.core.packet.GroupInviteReceivedPacket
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
import com.cbgm.sparrow.core.packet.IdentityAcknowledgementPacket
import com.cbgm.sparrow.core.packet.IdentityPacket
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.command.IncomingCommand
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.model.ReceivedPacket
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.rule.toGroupMemberActivation
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.rule.toGroupMemberActivationAcknowledgement
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.rule.toGroupReadyAcknowledgement
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.rule.toGroupWelcome

/** The workflow command for a group conversation packet, or null when no group workflow handles it. */
@Suppress("CyclomaticComplexMethod")
internal fun ReceivedPacket.toGroupCommand(): IncomingCommand? =
    when (val packet = packet) {
        is GroupChatMessagePacket -> IncomingCommand.ReceiveGroupMessage(context, packet)
        is GroupTitleUpdatedPacket -> IncomingCommand.ReceiveGroupTitle(context, packet)
        is GroupDescriptionUpdatedPacket -> IncomingCommand.ReceiveGroupDescription(context, packet)
        is GroupAvatarUpdatedPacket -> IncomingCommand.ReceiveGroupAvatar(context, packet)
        is GroupPinUpdatedPacket -> IncomingCommand.ReceiveGroupPin(context, packet)
        is GroupVerificationReceiptPacket -> IncomingCommand.ReceiveVerificationReceipt(context, packet)
        is GroupVerificationSnapshotRequestPacket -> IncomingCommand.ReceiveVerificationSnapshotRequest(context, packet)
        is GroupVerificationSnapshotPacket -> IncomingCommand.ReceiveVerificationSnapshot(context, packet)
        is GroupCreatedPacket -> IncomingCommand.ReceiveGroupWelcome(context, packet.toGroupWelcome())
        is GroupMemberActivatedPacket ->
            IncomingCommand.ReceiveGroupMemberActivation(context, packet.toGroupMemberActivation())
        is GroupMemberRemovedPacket -> IncomingCommand.ReceiveGroupMemberRemoval(context, packet)
        is GroupConversationDeletedPacket -> IncomingCommand.ReceiveGroupDeletion(context, packet)
        is GroupReadyAcknowledgementPacket ->
            IncomingCommand.ReceiveGroupReadyAcknowledgement(context, packet.toGroupReadyAcknowledgement())
        is GroupMemberActivationAcknowledgementPacket ->
            IncomingCommand.ReceiveGroupActivationAcknowledgement(
                context,
                packet.toGroupMemberActivationAcknowledgement()
            )
        is GroupLeaveRequestPacket -> IncomingCommand.ReceiveGroupLeaveRequest(context, packet)
        is GroupMemberPhoneNumberChangedPacket -> IncomingCommand.ReceiveGroupMemberPhoneNumber(context, packet)
        else -> null
    }

/** The workflow command for an identity or invitation packet, or null when no workflow handles it. */
@Suppress("CyclomaticComplexMethod")
internal fun ReceivedPacket.toControlCommand(): IncomingCommand? =
    when (val packet = packet) {
        is ContactInvitePacket -> IncomingCommand.ReceiveContactInvite(context, packet)
        is ContactInviteAcceptedPacket -> IncomingCommand.ReceiveContactInviteAccepted(context, packet)
        is ContactInviteDeclinedPacket -> IncomingCommand.ReceiveContactInviteDeclined(context, packet)
        is ContactReadyPacket -> IncomingCommand.ReceiveContactReady(context, packet)
        is DirectChatAuthorizationRevokedPacket -> IncomingCommand.ReceiveAuthorizationRevoked(context, packet)
        is IdentityPacket -> IncomingCommand.ReceiveManualIdentity(context, packet)
        is IdentityAcknowledgementPacket -> IncomingCommand.ReceiveIdentityAcknowledgement(context, packet)
        is GroupInvitePacket -> IncomingCommand.ReceiveGroupInvite(context, packet.toGroupInvite())
        is GroupInviteReceivedPacket -> IncomingCommand.ReceiveGroupInviteReceipt(context, packet.toGroupInviteReceipt())
        is GroupInviteDeclinedPacket -> IncomingCommand.ReceiveGroupInviteDecline(context, packet.toGroupInviteDecline())
        is GroupJoinRequestPacket -> IncomingCommand.ReceiveGroupJoinRequest(context, packet.toGroupJoinRequest())
        else -> null
    }
