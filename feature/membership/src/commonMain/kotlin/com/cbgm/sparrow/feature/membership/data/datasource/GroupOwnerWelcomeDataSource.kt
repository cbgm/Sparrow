package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipEventDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipPeerDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipPerspectiveDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipStatusDto
import com.cbgm.sparrow.feature.membership.data.engine.GroupMembershipLock
import com.cbgm.sparrow.feature.membership.data.engine.GroupPacketBroadcaster
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipStatusMapper
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity

/** Persists owner epoch and queues signed welcomes after a verified join request. */
internal class GroupOwnerWelcomeDataSource(
    private val store: GroupMembershipStoreDataSource,
    private val securityStore: GroupSecurityStoreDataSource,
    private val epoch: GroupEpochDataSource,
    private val ownerSecurity: GroupOwnerSecurityDataSource,
    private val epochSecurity: GroupEpochSecurityDataSource,
    private val groupPacketBroadcaster: GroupPacketBroadcaster,
    private val groupMembershipLock: GroupMembershipLock
) {
    suspend fun sendWelcome(
        sourceId: String,
        title: String,
        groupCreatedAtEpochMilliseconds: Long,
        memberEncryptionPublicKey: ByteArray,
        memberSigningPublicKey: ByteArray,
        memberPhoneNumber: String,
        updatedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ) = groupMembershipLock.withLock {
        val handshake = requireNotNull(store.findBySourceInvitationId(sourceId)) {
            "Group membership handshake was not found"
        }
        check(handshake.perspective == GroupMembershipPerspectiveDto.OWNER.name) {
            "Only the group owner can send a welcome"
        }
        if (handshake.status == GroupMembershipStatusDto.ACTIVE.name ||
            handshake.status == GroupMembershipStatusDto.WELCOME_SENT.name
        ) {
            return@withLock
        }
        check(handshake.status == GroupMembershipStatusDto.IDENTITY_READY.name) {
            "Group join identity was not confirmed"
        }

        val peer = GroupMembershipPeerDto(
            id = handshake.contactId,
            displayName = null,
            preferredPhoneNumber = memberPhoneNumber.trim().takeIf(String::isNotEmpty)
                ?: error("Accepted group member has no real phone number"),
            phoneNumbers = listOf(memberPhoneNumber.trim()),
            encryptionPublicKey = memberEncryptionPublicKey.copyOf(),
            signingPublicKey = memberSigningPublicKey.copyOf(),
            hasMutualIdentity = true
        )
        val currentState = securityStore.findState(handshake.groupId)
        securityStore.findCurrentRemoteMemberKey(handshake.groupId, peer.id)?.let { storedKey ->
            check(
                storedKey.encryptionPublicKey.contentEquals(memberEncryptionPublicKey) &&
                    storedKey.signingPublicKey.contentEquals(memberSigningPublicKey)
            ) {
                "Accepted group member identity does not match the installed epoch"
            }
        }
        val current = epoch.loadCurrentParticipantContacts(handshake.groupId)
            .filterNot { it.id == peer.id }
        val participants = (current + peer).sortedBy { it.id }
        val identity = localIdentity.publicIdentity
        val localSigning = localIdentity.signingKeyPair
        val phone = localIdentity.phoneNumber
        val payloads = epoch.createMemberPayloads(handshake.groupId, identity, phone, participants)
        val recipients = epoch.createRecipients(handshake.groupId, participants)
        if (currentState == null) {
            ownerSecurity.createOwnedGroup(
                groupId = handshake.groupId,
                title = title,
                createdAtEpochMilliseconds = groupCreatedAtEpochMilliseconds,
                memberPayloads = payloads,
                memberKeys = epoch.createMemberKeys(handshake.groupId, 1, participants),
                recipients = recipients,
                localSigningKeyPair = localSigning
            ).getOrThrow().also { created -> groupPacketBroadcaster.enqueueAll(created.welcomePacketsByContactId).getOrThrow() }
        } else if (current.isEmpty() && currentState.currentEpoch == 1) {
            // Creation has already persisted the owner-only first epoch and key.
            // Admit the first member to that SAME epoch, including recovery if
            // the initial welcome was committed before it was enqueued.
            ownerSecurity.createOwnedGroup(
                groupId = handshake.groupId,
                title = title,
                createdAtEpochMilliseconds = groupCreatedAtEpochMilliseconds,
                memberPayloads = payloads,
                memberKeys = epoch.createMemberKeys(handshake.groupId, 1, participants),
                recipients = recipients,
                localSigningKeyPair = localSigning
            ).getOrThrow().also { created -> groupPacketBroadcaster.enqueueAll(created.welcomePacketsByContactId).getOrThrow() }
        } else {
            // The rotation queues its welcomes in the same transaction as the new epoch.
            epochSecurity.rotateOwnedGroup(
                groupId = handshake.groupId,
                title = title,
                createdAtEpochMilliseconds = groupCreatedAtEpochMilliseconds,
                updatedAtEpochMilliseconds = updatedAtEpochMilliseconds,
                memberPayloads = payloads,
                memberKeys = epoch.createMemberKeys(handshake.groupId, currentState.currentEpoch + 1, participants),
                recipients = recipients,
                localSigningKeyPair = localSigning
            ).getOrThrow()
        }
        check(
            store.updateStatus(
                membershipId = handshake.membershipId,
                expectedStatus = GroupMembershipStatusDto.IDENTITY_READY.name,
                newStatus = GroupMembershipStatusMapper.transition(
                    handshake.status,
                    GroupMembershipEventDto.WELCOME_SENT
                ).name,
                updatedAt = maxOf(handshake.createdAtEpochMilliseconds, updatedAtEpochMilliseconds)
            ) == 1
        ) { "Group membership changed before welcome was queued" }
    }
}
