package com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime

import com.cbgm.sparrow.core.packet.ChatMessagePacket
import com.cbgm.sparrow.core.packet.OperationMessagePacket
import com.cbgm.sparrow.core.packet.PhoneNumberChangedPacket
import com.cbgm.sparrow.core.packet.ReadReceiptPacket
import kotlin.reflect.KClass

/** Restrict only ordinary direct-chat traffic; signed recovery invitations must still pass. */
internal fun blocksDirectPacketDuringIdentityReview(type: KClass<*>): Boolean =
    type == ChatMessagePacket::class || type == ReadReceiptPacket::class ||
        type == OperationMessagePacket::class || type == PhoneNumberChangedPacket::class
