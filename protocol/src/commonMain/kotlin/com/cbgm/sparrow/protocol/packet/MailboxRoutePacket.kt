package com.cbgm.sparrow.protocol.packet

import com.cbgm.sparrow.core.packet.SparrowPacket
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("mailbox_route")
data class MailboxRoutePacket(
    override val packetId: String,
    override val version: Int = 1,
    val deliveryRoute: MailboxDeliveryRouteDto
) : SparrowPacket
