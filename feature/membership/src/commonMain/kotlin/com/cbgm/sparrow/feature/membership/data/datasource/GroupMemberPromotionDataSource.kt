package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.membership.data.dto.GROUP_ADMIN_ROLE
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipPeerDto
import com.cbgm.sparrow.feature.membership.data.dto.isGroupAdminRole
import com.cbgm.sparrow.feature.membership.data.engine.GroupMembershipLock
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberPromotionResult
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity

internal class GroupMemberPromotionDataSource(
    private val groupEpochSecurity: GroupEpochSecurityDataSource,
    private val securityStore: GroupSecurityStoreDataSource,
    private val groupMembershipLock: GroupMembershipLock,
    private val epochDataSource: GroupEpochDataSource
) {
    suspend fun promoteMember(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberPromotionResult> =
        safeSuspendCall(logFailure = false) {
            require(groupId.isNotBlank()) { "Group ID must not be blank" }
            require(contactId.isNotBlank()) { "Contact ID must not be blank" }
            groupMembershipLock.withLock {
                promoteMemberLocked(groupId, contactId, context, localIdentity = localIdentity)
            }
        }

    private suspend fun promoteMemberLocked(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): GroupMemberPromotionResult {
        val currentEpoch =
            securityStore.findOwnedGroupEpoch(groupId)
                ?: error("Active group security state was not found")
        val participants = epochDataSource.findCurrentParticipants(groupId)
        val target =
            participants.firstOrNull { participant -> participant.contactId == contactId }
                ?: error("Only an active group member can be promoted")
        if (target.role.isGroupAdminRole()) {
            return GroupMemberPromotionResult(
                groupId = groupId,
                contactId = contactId,
                epoch = currentEpoch,
                updatedAtEpochMilliseconds = SystemClock.nowEpochMilliseconds()
            )
        }

        requireCurrentMemberKey(groupId, contactId)
        val updatedAt = maxOf(context.createdAtEpochMilliseconds, SystemClock.nowEpochMilliseconds())
        rotateLocked(groupId, currentEpoch, context, mapOf(contactId to GROUP_ADMIN_ROLE), updatedAt, localIdentity = localIdentity)
        return GroupMemberPromotionResult(
            groupId = groupId,
            contactId = contactId,
            epoch = currentEpoch + 1,
            updatedAtEpochMilliseconds = updatedAt
        )
    }

    /**
     * The member an admin named when leaving rotates once more: the departed admin generated the epoch it left
     * with and still knows that key. Only an admin that is still on [expectedEpoch] rotates, so a repeated
     * welcome never rotates twice.
     */
    suspend fun rotateAfterAdminLeft(
        groupId: String,
        expectedEpoch: Int,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            require(groupId.isNotBlank()) { "Group ID must not be blank" }
            groupMembershipLock.withLock {
                val state = securityStore.findState(groupId) ?: return@withLock
                if (!state.localRole.isGroupAdminRole() || state.currentEpoch != expectedEpoch) return@withLock
                val updatedAt = maxOf(context.createdAtEpochMilliseconds, SystemClock.nowEpochMilliseconds())
                rotateLocked(groupId, state.currentEpoch, context, emptyMap(), updatedAt, localIdentity = localIdentity)
            }
        }

    private suspend fun rotateLocked(
        groupId: String,
        currentEpoch: Int,
        context: GroupMembershipContext,
        roleOverrides: Map<String, String>,
        updatedAt: Long,
        localIdentity: LocalGroupIdentity
    ) {
        val contacts =
            epochDataSource
                .loadCurrentParticipantContacts(groupId)
                .sortedBy(GroupMembershipPeerDto::id)
        val localPublicIdentity = localIdentity.publicIdentity
        val localSigningKeyPair = localIdentity.signingKeyPair
        val localPhoneNumber = localIdentity.phoneNumber
        groupEpochSecurity
            .rotateOwnedGroup(
                groupId = groupId,
                title = context.title,
                createdAtEpochMilliseconds = context.createdAtEpochMilliseconds,
                updatedAtEpochMilliseconds = updatedAt,
                memberPayloads =
                    epochDataSource.createMemberPayloads(
                        groupId = groupId,
                        localIdentity = localPublicIdentity,
                        localPhoneNumber = localPhoneNumber,
                        contacts = contacts,
                        roleOverrides = roleOverrides
                    ),
                memberKeys = epochDataSource.createMemberKeys(groupId, currentEpoch + 1, contacts, roleOverrides),
                recipients = epochDataSource.createRecipients(groupId, contacts),
                localSigningKeyPair = localSigningKeyPair
            ).getOrThrow()
    }

    private suspend fun requireCurrentMemberKey(
        groupId: String,
        contactId: String
    ) =
        securityStore.findCurrentRemoteMemberKey(groupId, contactId)
            ?: error("Group member is not part of the current group epoch")
}
