package com.cbgm.sparrow.feature.conversationorchestration.membership.domain.repository
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemoval
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcome

/** Conversation projection of group lifecycle packets that Membership already authenticated. */
interface GroupIncomingConversationRepository {
    suspend fun recordWelcomeRestart(
        welcome: GroupWelcome,
        invitationId: String?,
        isFirstWelcome: Boolean,
        persistedAt: Long
    ): Result<Unit>

    suspend fun getParticipantIds(groupId: String): Result<List<String>>

    /**
     * Returns the contact IDs that are no longer participants after this welcome. Only the first welcome shows the
     * conversation and sets the title unconditionally; a rotation welcome keeps the unseen count, the visibility
     * and a title that an admin version replaced. When the welcome dropped this device's own change, the history
     * says so ([dropsLocalChange]).
     */
    suspend fun installWelcome(
        welcome: GroupWelcome,
        previousSigningKeysByContactId: Map<String, ByteArray>,
        previousPhoneNumbersByContactId: Map<String, String?>,
        contactIdsByMember: List<String?>,
        contactDisplayNames: Map<String, String>,
        isFirstWelcome: Boolean,
        persistedAt: Long,
        dropsLocalChange: Boolean
    ): Result<Set<String>>

    suspend fun applyRemoval(removal: GroupMemberRemoval): Result<Unit>

    suspend fun prepareDeletion(groupId: String): Result<Unit>

    suspend fun finishDeletion(groupId: String, deletedAtEpochMilliseconds: Long): Result<Unit>
}
