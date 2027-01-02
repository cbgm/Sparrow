package com.cbgm.sparrow.protocol.packet

import com.cbgm.sparrow.core.packet.ProtocolVersion
import com.cbgm.sparrow.core.packet.SparrowPacket
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The sender changed its phone number to [phoneNumber] (verified by SMS on its side). Sent once to every contact with
 * a direct chat, through that chat's encrypted transport, so only a contact who already holds the sender's keys learns
 * it.
 */
@Serializable
@SerialName("phone_number_changed")
data class PhoneNumberChangedPacket(
    override val packetId: String,
    override val version: Int = ProtocolVersion.CURRENT,
    val phoneNumber: String,
    val changedAtEpochMilliseconds: Long
) : SparrowPacket {
    init {
        require(packetId.isNotBlank()) { "Packet ID must not be blank" }
        require(version > 0) { "Protocol version must be positive" }
        require(phoneNumber.isNotBlank()) { "Phone number must not be blank" }
        require(changedAtEpochMilliseconds >= 0L) { "Change timestamp must not be negative" }
    }
}
