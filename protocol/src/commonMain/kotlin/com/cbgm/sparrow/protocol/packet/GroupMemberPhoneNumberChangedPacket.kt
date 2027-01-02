package com.cbgm.sparrow.protocol.packet

import com.cbgm.sparrow.core.base.serialization.ByteArrayAsBase64Serializer
import com.cbgm.sparrow.core.packet.ProtocolVersion
import com.cbgm.sparrow.core.packet.SparrowPacket
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A group member changed its phone number to [phoneNumber]. The numbers are part of the admins' signed member list,
 * so the member sends this to every admin of the group, signed with its member key; an admin checks it against the
 * member's current key and signs a new member list with the number.
 */
@Serializable
@SerialName("group_member_phone_number_changed")
data class GroupMemberPhoneNumberChangedPacket(
    override val packetId: String,
    override val version: Int = ProtocolVersion.CURRENT,
    val groupId: String,
    val epoch: Int,
    val phoneNumber: String,
    val changedAtEpochMilliseconds: Long,
    @Serializable(with = ByteArrayAsBase64Serializer::class)
    val memberSigningPublicKey: ByteArray,
    @Serializable(with = ByteArrayAsBase64Serializer::class)
    val memberSignature: ByteArray
) : SparrowPacket {
    init {
        require(packetId.isNotBlank()) { "Packet ID must not be blank" }
        require(version > 0) { "Protocol version must be positive" }
        require(groupId.isNotBlank()) { "Group ID must not be blank" }
        require(epoch > 0) { "Group epoch must be positive" }
        require(phoneNumber.isNotBlank()) { "Phone number must not be blank" }
        require(changedAtEpochMilliseconds >= 0L) { "Change timestamp must not be negative" }
        require(memberSigningPublicKey.isNotEmpty()) { "Member signing public key must not be empty" }
        require(memberSignature.isNotEmpty()) { "Member signature must not be empty" }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is GroupMemberPhoneNumberChangedPacket) return false

        return packetId == other.packetId &&
            version == other.version &&
            groupId == other.groupId &&
            epoch == other.epoch &&
            phoneNumber == other.phoneNumber &&
            changedAtEpochMilliseconds == other.changedAtEpochMilliseconds &&
            memberSigningPublicKey.contentEquals(other.memberSigningPublicKey) &&
            memberSignature.contentEquals(other.memberSignature)
    }

    override fun hashCode(): Int {
        var result = packetId.hashCode()
        result = 31 * result + version
        result = 31 * result + groupId.hashCode()
        result = 31 * result + epoch
        result = 31 * result + phoneNumber.hashCode()
        result = 31 * result + changedAtEpochMilliseconds.hashCode()
        result = 31 * result + memberSigningPublicKey.contentHashCode()
        result = 31 * result + memberSignature.contentHashCode()
        return result
    }
}
