package com.cbgm.sparrow.feature.membership.data.mapper

import com.cbgm.sparrow.data.database.entity.PendingGroupPacketEntity
import com.cbgm.sparrow.feature.membership.domain.model.PendingGroupPacket

internal fun PendingGroupPacketEntity.toPendingGroupPacket(): PendingGroupPacket =
    PendingGroupPacket(
        packetId = packetId,
        contactId = contactId,
        encodedPacket = encodedPacket,
        message = message?.toOutgoingGroupMessage()
    )
