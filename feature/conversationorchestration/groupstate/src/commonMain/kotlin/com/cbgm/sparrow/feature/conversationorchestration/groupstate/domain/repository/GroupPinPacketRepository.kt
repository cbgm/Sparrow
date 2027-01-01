package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupAdminContext
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupPinState
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.LoadPinnableMessagePartsUseCase
import com.cbgm.sparrow.protocol.packet.GroupPinUpdatedPacket

/** Signs, verifies and reads the admin-signed packet that synchronizes a group's pin slot. */
interface GroupPinPacketRepository {
    /** [storedParts] are the pinned message's stored parts ([LoadPinnableMessagePartsUseCase]), completing its snapshot. */
    suspend fun create(
        pin: GroupPinState,
        context: GroupAdminContext,
        storedParts: List<MessagePart>
    ): Result<GroupPinUpdatedPacket>

    suspend fun verify(packet: GroupPinUpdatedPacket): Result<Unit>

    /**
     * The pin slot a verified [packet] carries. [senderContactId]/[isMine] name who wrote the pinned message,
     * [pinnedByContactId]/[isPinnedByMe] who pinned it.
     */
    fun toGroupPinState(
        packet: GroupPinUpdatedPacket,
        senderContactId: String?,
        isMine: Boolean,
        pinnedByContactId: String?,
        isPinnedByMe: Boolean
    ): GroupPinState
}
