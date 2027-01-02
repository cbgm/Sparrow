package com.cbgm.sparrow.feature.conversationorchestration.membership.data.repository
import com.cbgm.sparrow.core.base.message.domain.model.MessageTransportMode
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.data.database.entity.ConversationEntity
import com.cbgm.sparrow.data.database.entity.ConversationParticipantEntity
import com.cbgm.sparrow.feature.conversationorchestration.membership.data.datasource.GroupIncomingConversationDataSource
import com.cbgm.sparrow.feature.conversationorchestration.membership.data.dto.PreviousGroupMembershipDto
import com.cbgm.sparrow.feature.conversationorchestration.membership.data.mapper.GroupSystemMessageMapper
import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.repository.GroupIncomingConversationRepository
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemoval
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcome

internal class GroupIncomingConversationRepositoryImpl(
    private val dataSource: GroupIncomingConversationDataSource
) : GroupIncomingConversationRepository {
    override suspend fun recordWelcomeRestart(
        welcome: GroupWelcome,
        invitationId: String?,
        isFirstWelcome: Boolean,
        persistedAt: Long
    ): Result<Unit> = safeSuspendCall(logFailure = false) {
        if (!isFirstWelcome) return@safeSuspendCall
        val latestEndAt = listOfNotNull(
            dataSource.findMessageTimestampByTransportMode(
                welcome.groupId,
                MessageTransportMode.LOCAL_GROUP_MEMBERSHIP_LEFT
            ),
            dataSource.findMessageTimestampByTransportMode(
                welcome.groupId,
                MessageTransportMode.LOCAL_GROUP_MEMBERSHIP_REMOVED
            )
        ).maxOrNull() ?: return@safeSuspendCall
        val latestStartAt = dataSource.findMessageTimestampByTransportMode(
            welcome.groupId,
            MessageTransportMode.LOCAL_GROUP_MEMBERSHIP_STARTED
        )
        if (latestStartAt != null && latestStartAt > latestEndAt) return@safeSuspendCall

        dataSource.upsertMessage(
            GroupSystemMessageMapper.localMembershipStarted(
                conversationId = welcome.groupId,
                referenceId = invitationId ?: welcome.packetId,
                epoch = welcome.epoch,
                createdAtEpochMilliseconds = persistedAt
            )
        )
    }

    override suspend fun getParticipantIds(groupId: String): Result<List<String>> =
        safeSuspendCall(logFailure = false) { dataSource.findConversationParticipants(groupId).map { it.contactId } }

    override suspend fun installWelcome(
        welcome: GroupWelcome,
        previousSigningKeysByContactId: Map<String, ByteArray>,
        previousPhoneNumbersByContactId: Map<String, String?>,
        contactIdsByMember: List<String?>,
        contactDisplayNames: Map<String, String>,
        isFirstWelcome: Boolean,
        persistedAt: Long,
        dropsLocalChange: Boolean
    ): Result<Set<String>> = safeSuspendCall(logFailure = false) {
        require(contactIdsByMember.size == welcome.members.size) {
            "Group welcome contact mapping is incomplete"
        }
        val previous = loadPreviousMembership(welcome.groupId, previousSigningKeysByContactId)
        val previouslyActiveIds = previous.participants.mapTo(hashSetOf()) { it.contactId }
        val current = welcome.members.mapIndexedNotNull { index, member ->
            val contactId = contactIdsByMember[index] ?: return@mapIndexedNotNull null
            if (previouslyActiveIds.isNotEmpty() && contactId !in previouslyActiveIds) {
                return@mapIndexedNotNull null
            }
            ConversationParticipantEntity(
                conversationId = welcome.groupId,
                contactId = contactId,
                role = member.role,
                joinedAtEpochMilliseconds = welcome.createdAtEpochMilliseconds
            )
        }
        val currentPhoneNumbers = welcome.members.mapIndexedNotNull { index, member ->
            contactIdsByMember[index]?.let { contactId -> contactId to member.phoneNumber }
        }.toMap()
        val removed = replaceMembership(
            welcome = welcome,
            previous = previous,
            current = current,
            changedPhoneNumbers = changedPhoneNumbers(current, previousPhoneNumbersByContactId, currentPhoneNumbers),
            contactDisplayNames = contactDisplayNames,
            persistedAt = persistedAt,
            dropsLocalChange = dropsLocalChange
        )
        dataSource.upsertWelcomeConversation(
            ConversationEntity(
                id = welcome.groupId,
                contactId = null,
                type = GROUP_CONVERSATION_TYPE,
                createdAtEpochMilliseconds = welcome.createdAtEpochMilliseconds,
                updatedAtEpochMilliseconds = persistedAt,
                isVisible = true
            ),
            title = welcome.title,
            isFirstWelcome = isFirstWelcome
        )
        removed
    }

    override suspend fun applyRemoval(removal: GroupMemberRemoval): Result<Unit> = safeSuspendCall(logFailure = false) {
        val wasLocallyHidden = dataSource.hasMessageWithTransportMode(
            conversationId = removal.groupId,
            transportMode = MessageTransportMode.LOCAL_CONVERSATION_DELETED
        )
        if (!wasLocallyHidden) {
            val message = if (removal.reason == GroupMemberRemoval.REASON_MEMBER_LEFT) {
                GroupSystemMessageMapper.localMembershipLeft(
                    conversationId = removal.groupId,
                    invitationId = removal.invitationId,
                    epoch = removal.epoch,
                    createdAtEpochMilliseconds = removal.removedAtEpochMilliseconds
                )
            } else {
                GroupSystemMessageMapper.localMembershipRemoved(
                    conversationId = removal.groupId,
                    invitationId = removal.invitationId,
                    epoch = removal.epoch,
                    createdAtEpochMilliseconds = removal.removedAtEpochMilliseconds
                )
            }
            dataSource.applyLocalGroupRemoval(message)
        }
        dataSource.deleteVerificationRows(removal.groupId)
    }

    override suspend fun prepareDeletion(groupId: String): Result<Unit> = safeSuspendCall(logFailure = false) {
        dataSource.deleteConversationParticipants(groupId)
        dataSource.deleteVerificationRows(groupId)
    }

    override suspend fun finishDeletion(
        groupId: String,
        deletedAtEpochMilliseconds: Long
    ): Result<Unit> = safeSuspendCall(logFailure = false) {
        dataSource.updateConversationTimestamp(groupId, deletedAtEpochMilliseconds)
    }

    private suspend fun loadPreviousMembership(
        groupId: String,
        previousSigningKeysByContactId: Map<String, ByteArray>
    ): PreviousGroupMembershipDto {
        val participants = dataSource.findConversationParticipants(groupId)
        return PreviousGroupMembershipDto(
            participants = participants,
            signingKeysByContactId = participants.associate { participant ->
                participant.contactId to previousSigningKeysByContactId[participant.contactId]
            }
        )
    }

    private fun droppedChangeMessages(welcome: GroupWelcome, persistedAt: Long, dropsLocalChange: Boolean) =
        listOfNotNull(
            GroupSystemMessageMapper
                .localChangeDropped(welcome.groupId, welcome.epoch, persistedAt)
                .takeIf { dropsLocalChange }
        )

    private suspend fun replaceMembership(
        welcome: GroupWelcome,
        previous: PreviousGroupMembershipDto,
        current: List<ConversationParticipantEntity>,
        changedPhoneNumbers: Map<String, String>,
        contactDisplayNames: Map<String, String>,
        persistedAt: Long,
        dropsLocalChange: Boolean
    ): Set<String> {
        val currentParticipantIds = current.mapTo(mutableSetOf()) { it.contactId }
        val previousParticipantIds = previous.participants.mapTo(mutableSetOf()) { it.contactId }
        val removedParticipantIds = previousParticipantIds - currentParticipantIds
        val removedMessages = previous.participants
            .filterNot { it.contactId in currentParticipantIds }
            .map { participant ->
                if (welcome.memberLeft(previous.signingKeysByContactId[participant.contactId])) {
                    GroupSystemMessageMapper.memberLeft(
                        conversationId = welcome.groupId,
                        epoch = welcome.epoch,
                        contactId = participant.contactId,
                        contactName = contactDisplayNames[participant.contactId] ?: "Member",
                        createdAtEpochMilliseconds = persistedAt
                    )
                } else {
                    GroupSystemMessageMapper.memberRemoved(
                        conversationId = welcome.groupId,
                        epoch = welcome.epoch,
                        contactId = participant.contactId,
                        contactName = contactDisplayNames[participant.contactId] ?: "Member",
                        createdAtEpochMilliseconds = persistedAt
                    )
                }
            }
        val addedMessages = if (previousParticipantIds.isNotEmpty()) {
            current.filterNot { it.contactId in previousParticipantIds }.map { participant ->
                GroupSystemMessageMapper.memberAdded(
                    conversationId = welcome.groupId,
                    epoch = welcome.epoch,
                    contactId = participant.contactId,
                    contactName = contactDisplayNames[participant.contactId] ?: "Member",
                    createdAtEpochMilliseconds = persistedAt
                )
            }
        } else {
            emptyList()
        }
        val phoneNumberMessages = changedPhoneNumbers.map { (contactId, phoneNumber) ->
            GroupSystemMessageMapper.memberPhoneNumberChanged(
                conversationId = welcome.groupId,
                epoch = welcome.epoch,
                contactId = contactId,
                phoneNumber = phoneNumber,
                createdAtEpochMilliseconds = persistedAt
            )
        }
        dataSource.replaceConversationParticipantsWithMessages(
            conversationId = welcome.groupId,
            participants = current,
            messages = removedMessages + addedMessages + phoneNumberMessages +
                droppedChangeMessages(welcome, persistedAt, dropsLocalChange)
        )
        return removedParticipantIds
    }

    /** Members that stay in the group with a number other than the one in the previous epoch, by contact ID. */
    private fun changedPhoneNumbers(
        current: List<ConversationParticipantEntity>,
        previousPhoneNumbers: Map<String, String?>,
        currentPhoneNumbers: Map<String, String?>
    ): Map<String, String> =
        current.mapNotNull { participant ->
            val previousNumber = previousPhoneNumbers[participant.contactId] ?: return@mapNotNull null
            val currentNumber = currentPhoneNumbers[participant.contactId] ?: return@mapNotNull null
            (participant.contactId to currentNumber).takeIf { previousNumber != currentNumber }
        }.toMap()

    private fun GroupWelcome.memberLeft(previousSigningPublicKey: ByteArray?): Boolean {
        val change = membershipChange ?: return false
        return change.reason == GroupMemberRemoval.REASON_MEMBER_LEFT &&
            previousSigningPublicKey?.contentEquals(change.memberSigningPublicKey) == true
    }

    private companion object {
        const val GROUP_CONVERSATION_TYPE = "GROUP"
    }
}
