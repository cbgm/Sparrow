package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.feature.membership.data.dto.GROUP_LEFT_ROLE
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipEventDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipPerspectiveDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipStatusDto
import com.cbgm.sparrow.feature.membership.data.dto.isGroupAdminRole
import com.cbgm.sparrow.feature.membership.data.engine.GroupMembershipLock
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipStatusMapper
import com.cbgm.sparrow.feature.membership.domain.model.GroupIncomingWelcomeAuthorization

/** Owns the membership/security state used by a received group welcome. Chats installs only chat state. */
internal class GroupIncomingWelcomeDataSource(
    private val membershipStore: GroupMembershipStoreDataSource,
    private val securityStore: GroupSecurityStoreDataSource,
    private val groupMembershipLock: GroupMembershipLock
) {
    suspend fun authorize(
        groupId: String,
        senderContactId: String,
        packetId: String,
        epoch: Int
    ): GroupIncomingWelcomeAuthorization? {
        val currentSecurity = securityStore.findState(groupId)
        if (currentSecurity?.localRole == GROUP_LEFT_ROLE) return null
        val firstWelcome = currentSecurity == null
        val membership = membershipStore.findByGroupAndContact(groupId, senderContactId)
        if (firstWelcome) {
            val accepted = membership ?: error("Accepted group membership was not found")
            check(accepted.status.isAcceptedWelcomeStatus()) {
                "Group welcome arrived before the membership was accepted"
            }
            check(packetId == "group-welcome-$groupId-${accepted.sourceInvitationId}-$epoch") {
                "Group welcome does not belong to the current membership"
            }
        }
        val previousMembers = currentSecurity?.let { security ->
            securityStore.findMemberKeys(groupId, security.currentEpoch)
        }.orEmpty()
        val previousKeys = previousMembers.associate { member -> member.contactId to member.signingPublicKey.copyOf() }
        val priorAuthority = currentSecurity?.let { security ->
            val member = securityStore.findAuthorityKey(groupId, epoch, security.currentEpoch, senderContactId)
                ?: error("Group update sender is not part of the current epoch")
            check(member.role.isGroupAdminRole()) { "Group update sender is not an admin" }
            member
        }
        return GroupIncomingWelcomeAuthorization(
            isFirstWelcome = firstWelcome,
            sourceInvitationId = membership?.sourceInvitationId,
            previousSigningKeysByContactId = previousKeys,
            previousPhoneNumbersByContactId = previousMembers.associate { member -> member.contactId to member.phoneNumber },
            priorAdminEncryptionPublicKey = priorAuthority?.encryptionPublicKey?.copyOf(),
            priorAdminSigningPublicKey = priorAuthority?.signingPublicKey?.copyOf()
        )
    }

    suspend fun complete(
        groupId: String,
        senderContactId: String,
        isFirstWelcome: Boolean,
        removedContactIds: Set<String>,
        persistedAt: Long
    ): Unit = groupMembershipLock.withLock {
        // A stale/removed owner membership must not be resurrected by an updated welcome.
        removedContactIds.forEach { contactId ->
            val membership = membershipStore.findByGroupContactAndPerspective(
                groupId,
                contactId,
                GroupMembershipPerspectiveDto.OWNER.name
            ) ?: return@forEach
            if (membership.status.isTerminalMembershipStatus()) return@forEach
            membershipStore.updateStatus(
                membershipId = membership.membershipId,
                expectedStatus = membership.status,
                newStatus = GroupMembershipStatusDto.REMOVED.name,
                updatedAt = persistedAt
            )
        }

        val membership = membershipStore.findByGroupAndContact(groupId, senderContactId)
            ?: return@withLock
        when (membership.status) {
            GroupMembershipStatusDto.JOIN_REQUEST_SENT.name -> {
                val updated = membershipStore.updateStatus(
                    membershipId = membership.membershipId,
                    expectedStatus = GroupMembershipStatusDto.JOIN_REQUEST_SENT.name,
                    newStatus = GroupMembershipStatusMapper.transition(
                        membership.status,
                        GroupMembershipEventDto.WELCOME_RECEIVED
                    ).name,
                    updatedAt = maxOf(membership.createdAtEpochMilliseconds, persistedAt)
                )
                check(updated == 1) { "Group membership changed while the welcome was applied" }
            }
            GroupMembershipStatusDto.WAITING_FOR_ACTIVATION.name,
            GroupMembershipStatusDto.ACTIVE.name,
            GroupMembershipStatusDto.LEAVE_REQUESTED.name -> Unit
            else -> rejectUnacceptedFirstWelcome(isFirstWelcome)
        }
    }

    private fun rejectUnacceptedFirstWelcome(isFirstWelcome: Boolean) {
        if (isFirstWelcome) error("Group welcome arrived before the membership was accepted")
    }

    private fun String.isAcceptedWelcomeStatus() =
        this == GroupMembershipStatusDto.JOIN_REQUEST_SENT.name ||
            this == GroupMembershipStatusDto.WAITING_FOR_ACTIVATION.name ||
            this == GroupMembershipStatusDto.ACTIVE.name ||
            this == GroupMembershipStatusDto.LEAVE_REQUESTED.name

    private fun String.isTerminalMembershipStatus() =
        this == GroupMembershipStatusDto.FAILED.name ||
            this == GroupMembershipStatusDto.REMOVED.name ||
            this == GroupMembershipStatusDto.GROUP_DELETED.name
}
