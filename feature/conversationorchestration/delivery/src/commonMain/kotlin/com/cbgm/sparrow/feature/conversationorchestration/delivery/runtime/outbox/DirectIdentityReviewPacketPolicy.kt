package com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.outbox

import com.cbgm.sparrow.protocol.packet.ChatMessagePacket
import com.cbgm.sparrow.protocol.packet.OperationMessagePacket
import com.cbgm.sparrow.protocol.packet.PhoneNumberChangedPacket
import com.cbgm.sparrow.protocol.packet.ReadReceiptPacket
import kotlin.reflect.KClass

/** Restrict only ordinary direct-chat traffic; signed recovery invitations must still pass. */
internal fun blocksDirectPacketDuringIdentityReview(type: KClass<*>): Boolean =
    type == ChatMessagePacket::class || type == ReadReceiptPacket::class ||
        type == OperationMessagePacket::class || type == PhoneNumberChangedPacket::class
