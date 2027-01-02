package com.cbgm.sparrow.feature.identity.data.mapper

import com.cbgm.sparrow.data.database.entity.PendingIdentityPacketEntity
import com.cbgm.sparrow.feature.identity.domain.model.PendingIdentityPacket

internal fun PendingIdentityPacketEntity.toPendingIdentityPacket(): PendingIdentityPacket =
    PendingIdentityPacket(
        packetId = packetId,
        contactId = contactId,
        encodedPacket = encodedPacket,
        resendIfQueued = resendIfQueued
    )
