package com.cbgm.sparrow.feature.conversationorchestration.membership.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.repository.GroupIncomingConversationRepository
import com.cbgm.sparrow.protocol.packet.GroupCreatedPacket

class InstallGroupConversationWelcomeUseCase(
    private val repository: GroupIncomingConversationRepository
) {
    suspend operator fun invoke(
        packet: GroupCreatedPacket,
        previousSigningKeysByContactId: Map<String, ByteArray>,
        previousPhoneNumbersByContactId: Map<String, String?>,
        contactIdsByMember: List<String?>,
        contactDisplayNames: Map<String, String>,
        isFirstWelcome: Boolean,
        persistedAt: Long,
        dropsLocalChange: Boolean
    ): Result<Set<String>> =
        repository.installWelcome(
            packet = packet,
            previousSigningKeysByContactId = previousSigningKeysByContactId,
            previousPhoneNumbersByContactId = previousPhoneNumbersByContactId,
            contactIdsByMember = contactIdsByMember,
            contactDisplayNames = contactDisplayNames,
            isFirstWelcome = isFirstWelcome,
            persistedAt = persistedAt,
            dropsLocalChange = dropsLocalChange
        )
}
