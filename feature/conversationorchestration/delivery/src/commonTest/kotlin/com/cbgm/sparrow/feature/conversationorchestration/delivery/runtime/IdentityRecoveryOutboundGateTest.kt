package com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime

import com.cbgm.sparrow.core.packet.ChatMessagePacket
import com.cbgm.sparrow.core.packet.ContactInvitePacket
import com.cbgm.sparrow.core.packet.GroupChatMessagePacket
import com.cbgm.sparrow.core.packet.OperationMessagePacket
import com.cbgm.sparrow.core.packet.ReadReceiptPacket
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Direct packet categories blocked while a replacement identity awaits verification. */
class IdentityRecoveryOutboundGateTest {
    @Test fun directContentAndMetadataRequireStableIdentity() {
        assertTrue(blocksDirectPacketDuringIdentityReview(ChatMessagePacket::class))
        assertTrue(blocksDirectPacketDuringIdentityReview(ReadReceiptPacket::class))
        assertTrue(blocksDirectPacketDuringIdentityReview(OperationMessagePacket::class))
    }

    @Test fun signedInvitationsAndGroupChatRemainOutsideDirectGate() {
        assertFalse(blocksDirectPacketDuringIdentityReview(ContactInvitePacket::class))
        assertFalse(blocksDirectPacketDuringIdentityReview(GroupChatMessagePacket::class))
    }
}
