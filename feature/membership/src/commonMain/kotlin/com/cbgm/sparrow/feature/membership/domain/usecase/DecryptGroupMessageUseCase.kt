package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.repository.GroupSecurityRepository
import com.cbgm.sparrow.protocol.packet.GroupChatMessagePacket

class DecryptGroupMessageUseCase(
    private val repository: GroupSecurityRepository
) {
    suspend operator fun invoke(packet: GroupChatMessagePacket, senderContactId: String): Result<String> =
        repository.decryptMessage(packet = packet, senderContactId = senderContactId)
}
