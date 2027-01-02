package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository

import com.cbgm.sparrow.core.packet.GroupTitleUpdatedPacket
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupAdminContext
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupTitleState

/** Signs and verifies the admin-signed packet that synchronizes the group title. */
interface GroupTitlePacketRepository {
    suspend fun create(state: GroupTitleState, context: GroupAdminContext): Result<GroupTitleUpdatedPacket>

    suspend fun verify(packet: GroupTitleUpdatedPacket): Result<Unit>
}
