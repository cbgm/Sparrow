package com.cbgm.sparrow.feature.membership.domain.model

import com.cbgm.sparrow.core.packet.ProtocolVersion

/** One member as the admin signs it into a welcome or an activation. */
data class GroupMember(
    val displayName: String?,
    val encryptionPublicKey: ByteArray,
    val signingPublicKey: ByteArray,
    val role: String,
    val phoneNumber: String? = null
)

/** Why a welcome starts a new epoch: [reason] is why the member with [memberSigningPublicKey] is gone. */
data class GroupMembershipChange(
    val reason: String,
    val memberSigningPublicKey: ByteArray
)

/** The admin's signed group epoch for one member, with the group key wrapped for that member. */
data class GroupWelcome(
    override val packetId: String,
    val version: Int = ProtocolVersion.CURRENT,
    val groupId: String,
    val title: String,
    val createdAtEpochMilliseconds: Long,
    val epoch: Int,
    val members: List<GroupMember>,
    val wrappedGroupKey: ByteArray,
    val ownerSignature: ByteArray,
    val membershipChange: GroupMembershipChange? = null
) : OutgoingGroupMessage

/** The admin's signed note that [member] joined the epoch, sent in [activationRound]. */
data class GroupMemberActivation(
    override val packetId: String,
    val version: Int = ProtocolVersion.CURRENT,
    val groupId: String,
    val epoch: Int,
    val activationId: String,
    val member: GroupMember,
    val activatedAtEpochMilliseconds: Long,
    val activationRound: Int,
    val ownerSignature: ByteArray
) : OutgoingGroupMessage {
    companion object {
        const val FINAL_ROUND = 0
        const val DISCOVERY_ROUND = 1
        const val RECIPROCAL_ROUND = 2
    }
}

/** A member's signed answer to a [GroupMemberActivation]. */
data class GroupMemberActivationAcknowledgement(
    override val packetId: String,
    val version: Int = ProtocolVersion.CURRENT,
    val groupId: String,
    val epoch: Int,
    val activationPacketId: String,
    val activationId: String,
    val activationRound: Int,
    val activatedMemberSigningPublicKey: ByteArray,
    val acknowledgingMemberSigningPublicKey: ByteArray,
    val acknowledgedAtEpochMilliseconds: Long,
    val memberSignature: ByteArray
) : OutgoingGroupMessage

/** A member's signed proof that it installed the epoch of welcome [welcomePacketId]. */
data class GroupReadyAcknowledgement(
    override val packetId: String,
    val version: Int = ProtocolVersion.CURRENT,
    val groupId: String,
    val epoch: Int,
    val welcomePacketId: String,
    val keyConfirmation: ByteArray,
    val memberSignature: ByteArray
) : OutgoingGroupMessage
