package com.cbgm.sparrow.feature.membership.domain.model

import com.cbgm.sparrow.core.packet.ProtocolVersion

/** A member's signed request to leave the group, sent to its admins. */
data class GroupLeaveRequest(
    override val packetId: String,
    val version: Int = ProtocolVersion.CURRENT,
    val invitationId: String,
    val groupId: String,
    val epoch: Int,
    val challenge: ByteArray,
    val memberSigningPublicKey: ByteArray,
    val requestedAtEpochMilliseconds: Long,
    val memberSignature: ByteArray
) : OutgoingGroupMessage

/** The admin's signed removal of a member; [epoch] is [PENDING_INVITATION_EPOCH] when it cancels an invitation. */
data class GroupMemberRemoval(
    override val packetId: String,
    val version: Int = ProtocolVersion.CURRENT,
    val invitationId: String,
    val groupId: String,
    val epoch: Int,
    val reason: String = REASON_REMOVED_BY_OWNER,
    val challenge: ByteArray,
    val removedMemberSigningPublicKey: ByteArray,
    val removedAtEpochMilliseconds: Long,
    val ownerSignature: ByteArray
) : OutgoingGroupMessage {
    companion object {
        const val PENDING_INVITATION_EPOCH = 0
        const val REASON_REMOVED_BY_OWNER = "REMOVED_BY_OWNER"
        const val REASON_MEMBER_LEFT = "MEMBER_LEFT"
    }
}

/** A member's signed new phone number, sent to the admins who sign it into the member list. */
data class GroupMemberPhoneNumberChange(
    override val packetId: String,
    val version: Int = ProtocolVersion.CURRENT,
    val groupId: String,
    val epoch: Int,
    val phoneNumber: String,
    val changedAtEpochMilliseconds: Long,
    val memberSigningPublicKey: ByteArray,
    val memberSignature: ByteArray
) : OutgoingGroupMessage

/** The owner's signed deletion of the group; [epoch] is [PENDING_GROUP_EPOCH] before the member joined. */
data class GroupConversationDeletion(
    override val packetId: String,
    val version: Int = ProtocolVersion.CURRENT,
    val invitationId: String,
    val groupId: String,
    val epoch: Int,
    val challenge: ByteArray,
    val deletedAtEpochMilliseconds: Long,
    val ownerSignature: ByteArray
) : OutgoingGroupMessage {
    companion object {
        const val PENDING_GROUP_EPOCH = 0
    }
}
