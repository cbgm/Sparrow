package com.cbgm.sparrow.feature.membership.data.repository

import com.cbgm.sparrow.core.util.id.IdGenerator
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.data.database.entity.GroupMembershipEntity
import com.cbgm.sparrow.feature.membership.data.datasource.GroupMembershipPacketDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupMembershipStoreDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupOwnerWelcomeDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupSecurityStoreDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.PendingGroupPacketLocalDataSource
import com.cbgm.sparrow.feature.membership.data.dto.GROUP_LEFT_ROLE
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipEventDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipPerspectiveDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipStatusDto
import com.cbgm.sparrow.feature.membership.data.engine.GroupMembershipLock
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipStatusMapper
import com.cbgm.sparrow.feature.membership.data.mapper.toMembershipResult
import com.cbgm.sparrow.feature.membership.domain.model.GroupInvite
import com.cbgm.sparrow.feature.membership.domain.model.GroupInviteDecline
import com.cbgm.sparrow.feature.membership.domain.model.GroupInviteReceipt
import com.cbgm.sparrow.feature.membership.domain.model.GroupJoinRequest
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.model.IncomingMembershipOffer
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity
import com.cbgm.sparrow.feature.membership.domain.model.MembershipDeclineDisposition
import com.cbgm.sparrow.feature.membership.domain.model.MembershipDeclineResult
import com.cbgm.sparrow.feature.membership.domain.model.MembershipHandshake
import com.cbgm.sparrow.feature.membership.domain.model.MembershipJoinRequest
import com.cbgm.sparrow.feature.membership.domain.model.MembershipResult
import com.cbgm.sparrow.feature.membership.domain.model.MembershipSigningProof
import com.cbgm.sparrow.feature.membership.domain.model.MembershipSourceIds
import com.cbgm.sparrow.feature.membership.domain.model.MembershipStatus
import com.cbgm.sparrow.feature.membership.domain.model.PendingMembershipInvite
import com.cbgm.sparrow.feature.membership.domain.model.StartedMembershipHandshake
import com.cbgm.sparrow.feature.membership.domain.repository.MembershipRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class MembershipRepositoryImpl(
    private val membershipStore: GroupMembershipStoreDataSource,
    private val groupMembershipLock: GroupMembershipLock,
    private val groupMembershipPacketDataSource: GroupMembershipPacketDataSource,
    private val pendingGroupPacketLocalDataSource: PendingGroupPacketLocalDataSource,
    private val groupOwnerWelcome: GroupOwnerWelcomeDataSource,
    private val securityStore: GroupSecurityStoreDataSource
) : MembershipRepository {
    override fun observeResults(): Flow<List<MembershipResult>> =
        membershipStore
            .observeAll()
            .map { memberships -> memberships.map { membership -> membership.toMembershipResult() } }
            .distinctUntilChanged()

    override suspend fun startHandshake(
        groupId: String,
        title: String,
        peerId: String,
        localIdentity: LocalGroupIdentity
    ): Result<StartedMembershipHandshake> =
        safeSuspendCall(logFailure = false) {
            require(groupId.isNotBlank()) { "Group ID must not be blank" }
            require(title.isNotBlank()) { "Group title must not be blank" }
            require(peerId.isNotBlank()) { "Peer ID must not be blank" }

            val now = SystemClock.nowEpochMilliseconds()

            val sourceId = IdGenerator.generate(prefix = MembershipSourceIds.PREFIX)
            val expiresAt = now + MembershipHandshake.VALIDITY_MILLISECONDS
            val localPublicIdentity = localIdentity.publicIdentity
            val signingKeyPair = localIdentity.signingKeyPair
            val invite =
                groupMembershipPacketDataSource
                    .createInvite(
                        invitationId = sourceId,
                        groupId = groupId,
                        title = title,
                        createdAtEpochMilliseconds = now,
                        expiresAtEpochMilliseconds = expiresAt,
                        ownerIdentity = localPublicIdentity,
                        ownerSigningKeyPair = signingKeyPair,
                        profilePicture = localIdentity.profilePicture
                    ).getOrThrow()

            stageOwnerHandshake(
                groupId = groupId,
                peerId = peerId,
                sourceId = sourceId,
                challenge = invite.challenge,
                createdAtEpochMilliseconds = now
            )

            pendingGroupPacketLocalDataSource.saveMessage(peerId, invite).getOrElse { error ->
                membershipStore.deleteBySourceInvitationId(sourceId)
                throw error
            }

            StartedMembershipHandshake(
                sourceId = sourceId,
                groupId = groupId,
                peerId = peerId,
                createdAtEpochMilliseconds = now,
                expiresAtEpochMilliseconds = expiresAt
            )
        }

    override suspend fun findPendingHandshake(groupId: String, peerId: String): Result<PendingMembershipInvite?> =
        safeSuspendCall(logFailure = false) {
            val membership =
                membershipStore.findByGroupContactAndPerspective(
                    groupId = groupId,
                    contactId = peerId,
                    perspective = GroupMembershipPerspectiveDto.OWNER.name
                ) ?: return@safeSuspendCall null
            if (membership.status != GroupMembershipStatusDto.STAGED.name) return@safeSuspendCall null
            val packetId = INVITE_PACKET_ID_PREFIX + membership.sourceInvitationId
            PendingMembershipInvite(
                handshake =
                    StartedMembershipHandshake(
                        sourceId = membership.sourceInvitationId,
                        groupId = membership.groupId,
                        peerId = membership.contactId,
                        createdAtEpochMilliseconds = membership.createdAtEpochMilliseconds,
                        expiresAtEpochMilliseconds =
                            membership.createdAtEpochMilliseconds + MembershipHandshake.VALIDITY_MILLISECONDS
                    ),
                packetId = packetId,
                isWaitingForOutbox = pendingGroupPacketLocalDataSource.contains(packetId)
            )
        }

    override suspend fun inspectIncomingOffer(
        peerId: String,
        invite: GroupInvite
    ): Result<IncomingMembershipOffer> =
        safeSuspendCall(logFailure = false) {
            require(peerId.isNotBlank()) { "Peer ID must not be blank" }
            groupMembershipPacketDataSource.verifyInvite(invite).getOrThrow()
            IncomingMembershipOffer(
                sourceId = invite.invitationId,
                groupId = invite.groupId,
                peerId = peerId,
                title = invite.title,
                createdAtEpochMilliseconds = invite.createdAtEpochMilliseconds,
                expiresAtEpochMilliseconds = invite.expiresAtEpochMilliseconds,
                ownerEncryptionPublicKey = invite.ownerEncryptionPublicKey.copyOf(),
                ownerSigningPublicKey = invite.ownerSigningPublicKey.copyOf()
            )
        }

    override suspend fun receiveIncomingOffer(
        peerId: String,
        invite: GroupInvite,
        receivedAtEpochMilliseconds: Long,
        shouldStage: Boolean,
        localIdentity: LocalGroupIdentity
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            groupMembershipPacketDataSource.verifyInvite(invite).getOrThrow()
            val existing = membershipStore.findBySourceInvitationId(invite.invitationId)
            if (existing != null) {
                validateExistingIncoming(existing, peerId, invite)
                acknowledgeIncomingOffer(peerId, invite, receivedAtEpochMilliseconds, localIdentity = localIdentity)
                return@safeSuspendCall
            }

            if (shouldStage) {
                stageMemberHandshake(
                    peerId = peerId,
                    invite = invite,
                    receivedAtEpochMilliseconds = receivedAtEpochMilliseconds
                )
            }

            acknowledgeIncomingOffer(peerId, invite, receivedAtEpochMilliseconds, localIdentity = localIdentity)
        }

    override suspend fun getHandshake(sourceId: String): Result<MembershipHandshake?> =
        safeSuspendCall(logFailure = false) {
            membershipStore.findBySourceInvitationId(sourceId)?.toDomainHandshake()
        }

    override suspend fun acceptHandshake(sourceId: String, localIdentity: LocalGroupIdentity): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val membership = requireMemberHandshake(sourceId)
            check(membership.status == GroupMembershipStatusDto.STAGED.name) {
                "Membership cannot be accepted from status ${membership.status}"
            }

            val localPublicIdentity = localIdentity.publicIdentity
            val signingKeyPair = localIdentity.signingKeyPair
            val joinRequest =
                groupMembershipPacketDataSource
                    .createJoinRequest(
                        invitationId = membership.sourceInvitationId,
                        groupId = membership.groupId,
                        challenge = membership.challenge,
                        memberIdentity = localPublicIdentity,
                        memberSigningKeyPair = signingKeyPair,
                        profilePicture = localIdentity.profilePicture
                    ).getOrThrow()

            val updatedAt = maxOf(membership.createdAtEpochMilliseconds, SystemClock.nowEpochMilliseconds())
            transition(
                sourceId = membership.sourceInvitationId,
                event = GroupMembershipEventDto.JOIN_REQUESTED,
                updatedAtEpochMilliseconds = updatedAt
            )

            pendingGroupPacketLocalDataSource.saveMessage(membership.contactId, joinRequest).getOrElse { error ->
                transition(
                    sourceId = membership.sourceInvitationId,
                    event = GroupMembershipEventDto.JOIN_SEND_FAILED,
                    updatedAtEpochMilliseconds = SystemClock.nowEpochMilliseconds()
                )
                throw error
            }
        }

    override suspend fun declineHandshake(sourceId: String, localIdentity: LocalGroupIdentity): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val membership = requireMemberHandshake(sourceId)
            check(membership.status == GroupMembershipStatusDto.STAGED.name) {
                "Membership cannot be declined from status ${membership.status}"
            }

            val signingKeyPair = localIdentity.signingKeyPair
            val decline =
                groupMembershipPacketDataSource
                    .createDecline(
                        invitationId = membership.sourceInvitationId,
                        groupId = membership.groupId,
                        challenge = membership.challenge,
                        memberSigningKeyPair = signingKeyPair
                    ).getOrThrow()
            pendingGroupPacketLocalDataSource.saveMessage(membership.contactId, decline).getOrThrow()
            membershipStore.deleteBySourceInvitationId(sourceId)
        }

    override suspend fun receiveOfferReceipt(
        peerId: String,
        receipt: GroupInviteReceipt
    ): Result<MembershipSigningProof?> =
        safeSuspendCall(logFailure = false) {
            val membership = membershipStore.findBySourceInvitationId(receipt.invitationId)
                ?: return@safeSuspendCall null
            check(membership.perspective == GroupMembershipPerspectiveDto.OWNER.name) {
                "Membership receipt does not belong to an owner-side handshake"
            }
            validateMembershipPacket(
                membership = membership,
                peerId = peerId,
                groupId = receipt.groupId,
                challenge = receipt.challenge
            )
            groupMembershipPacketDataSource.verifyInviteReceived(receipt).getOrThrow()
            MembershipSigningProof(
                sourceId = membership.sourceInvitationId,
                groupId = membership.groupId,
                peerId = peerId,
                signingPublicKey = receipt.memberSigningPublicKey.copyOf()
            )
        }

    override suspend fun receiveDecline(
        peerId: String,
        decline: GroupInviteDecline
    ): Result<MembershipDeclineResult?> =
        safeSuspendCall(logFailure = false) {
            val membership = membershipStore.findBySourceInvitationId(decline.invitationId)
                ?: return@safeSuspendCall null
            validateMembershipPacket(
                membership = membership,
                peerId = peerId,
                groupId = decline.groupId,
                challenge = decline.challenge
            )
            groupMembershipPacketDataSource.verifyDecline(decline).getOrThrow()

            val disposition =
                if (
                    membership.status == GroupMembershipStatusDto.WELCOME_SENT.name ||
                    membership.status == GroupMembershipStatusDto.ACTIVE.name
                ) {
                    MembershipDeclineDisposition.ACTIVE_MEMBER
                } else {
                    check(membership.status == GroupMembershipStatusDto.STAGED.name) {
                        "Membership cannot be declined from status ${membership.status}"
                    }
                    MembershipDeclineDisposition.PENDING_HANDSHAKE
                }

            MembershipDeclineResult(
                sourceId = membership.sourceInvitationId,
                groupId = membership.groupId,
                peerId = peerId,
                signingPublicKey = decline.memberSigningPublicKey.copyOf(),
                disposition = disposition
            )
        }

    override suspend fun receiveJoinRequest(
        peerId: String,
        joinRequest: GroupJoinRequest
    ): Result<MembershipJoinRequest?> =
        safeSuspendCall(logFailure = false) {
            val membership = membershipStore.findBySourceInvitationId(joinRequest.invitationId)
                ?: return@safeSuspendCall null
            validateMembershipPacket(
                membership = membership,
                peerId = peerId,
                groupId = joinRequest.groupId,
                challenge = joinRequest.challenge
            )
            groupMembershipPacketDataSource.verifyJoinRequest(joinRequest).getOrThrow()

            val alreadyAccepted =
                membership.status == GroupMembershipStatusDto.WELCOME_SENT.name ||
                    membership.status == GroupMembershipStatusDto.ACTIVE.name
            check(
                alreadyAccepted ||
                    membership.status == GroupMembershipStatusDto.STAGED.name ||
                    membership.status == GroupMembershipStatusDto.IDENTITY_READY.name
            ) {
                "Unsupported membership status: ${membership.status}"
            }

            MembershipJoinRequest(
                sourceId = membership.sourceInvitationId,
                groupId = membership.groupId,
                peerId = peerId,
                memberEncryptionPublicKey = joinRequest.memberEncryptionPublicKey.copyOf(),
                memberSigningPublicKey = joinRequest.memberSigningPublicKey.copyOf(),
                alreadyAccepted = alreadyAccepted
            )
        }

    override suspend fun confirmJoinIdentity(
        sourceId: String,
        updatedAtEpochMilliseconds: Long,
        context: GroupMembershipContext,
        memberEncryptionPublicKey: ByteArray,
        memberSigningPublicKey: ByteArray,
        memberPhoneNumber: String,
        localIdentity: LocalGroupIdentity
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val membership = requireNotNull(membershipStore.findBySourceInvitationId(sourceId)) {
                "Membership handshake was not found"
            }
            check(membership.perspective == GroupMembershipPerspectiveDto.OWNER.name) {
                "Only the owner may send a group welcome"
            }
            if (membership.status == GroupMembershipStatusDto.STAGED.name) {
                transition(sourceId, GroupMembershipEventDto.IDENTITY_CONFIRMED, updatedAtEpochMilliseconds)
            } else {
                check(
                    membership.status in setOf(
                        GroupMembershipStatusDto.IDENTITY_READY.name,
                        GroupMembershipStatusDto.WELCOME_SENT.name,
                        GroupMembershipStatusDto.ACTIVE.name
                    )
                ) { "Unsupported membership status: ${membership.status}" }
            }
            // A join acknowledgement is not an installed group epoch. Persist an
            // authenticated owner epoch and save a signed welcome before the
            // membership can progress to member-ready/active.
            groupOwnerWelcome.sendWelcome(
                sourceId = sourceId,
                title = context.title,
                groupCreatedAtEpochMilliseconds = context.createdAtEpochMilliseconds,
                memberEncryptionPublicKey = memberEncryptionPublicKey,
                memberSigningPublicKey = memberSigningPublicKey,
                memberPhoneNumber = memberPhoneNumber,
                updatedAtEpochMilliseconds = updatedAtEpochMilliseconds,
                localIdentity = localIdentity
            )
        }

    override suspend fun markRemoved(
        sourceId: String,
        updatedAtEpochMilliseconds: Long
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            transition(
                sourceId = sourceId,
                event = GroupMembershipEventDto.REMOVE,
                updatedAtEpochMilliseconds = updatedAtEpochMilliseconds
            )
        }

    override suspend fun clearHandshake(sourceId: String): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            membershipStore.deleteBySourceInvitationId(sourceId)
        }

    private suspend fun stageOwnerHandshake(
        groupId: String,
        peerId: String,
        sourceId: String,
        challenge: ByteArray,
        createdAtEpochMilliseconds: Long
    ) {
        groupMembershipLock.withLock {
            val existing =
                membershipStore.findByGroupContactAndPerspective(
                    groupId = groupId,
                    contactId = peerId,
                    perspective = GroupMembershipPerspectiveDto.OWNER.name
                )
            check(existing == null || existing.status.canBeReplacedForFreshHandshake()) {
                "Peer already has an active membership handshake"
            }

            membershipStore.replaceForGroupAndContact(
                GroupMembershipEntity(
                    membershipId = IdGenerator.generate(prefix = "group-membership"),
                    sourceInvitationId = sourceId,
                    groupId = groupId,
                    contactId = peerId,
                    perspective = GroupMembershipPerspectiveDto.OWNER.name,
                    status = GroupMembershipStatusDto.STAGED.name,
                    challenge = challenge.copyOf(),
                    createdAtEpochMilliseconds = createdAtEpochMilliseconds,
                    updatedAtEpochMilliseconds = createdAtEpochMilliseconds
                )
            )
        }
    }

    private suspend fun stageMemberHandshake(
        peerId: String,
        invite: GroupInvite,
        receivedAtEpochMilliseconds: Long
    ) {
        groupMembershipLock.withLock {
            // Original group flow: a *new, verified* invitation starts a new local
            // membership after the previous one was left. The retired security state
            // must not make its welcome look like an update of the old membership.
            // Never clear a live group, or clear a retired group for a stale invite.
            val retired = securityStore.findState(invite.groupId)
            if (retired?.localRole == GROUP_LEFT_ROLE) {
                check(invite.createdAtEpochMilliseconds > retired.updatedAtEpochMilliseconds) {
                    "Group re-invitation predates local membership retirement"
                }
            }
            membershipStore.replaceForGroupAndContact(
                GroupMembershipEntity(
                    membershipId = IdGenerator.generate(prefix = "group-membership"),
                    sourceInvitationId = invite.invitationId,
                    groupId = invite.groupId,
                    contactId = peerId,
                    perspective = GroupMembershipPerspectiveDto.MEMBER.name,
                    status = GroupMembershipStatusDto.STAGED.name,
                    challenge = invite.challenge.copyOf(),
                    ownerEncryptionPublicKey = invite.ownerEncryptionPublicKey.copyOf(),
                    ownerSigningPublicKey = invite.ownerSigningPublicKey.copyOf(),
                    createdAtEpochMilliseconds = invite.createdAtEpochMilliseconds,
                    updatedAtEpochMilliseconds =
                        maxOf(invite.createdAtEpochMilliseconds, receivedAtEpochMilliseconds)
                )
            )
            if (retired?.localRole == GROUP_LEFT_ROLE) {
                securityStore.deleteGroup(invite.groupId)
            }
        }
    }

    private suspend fun acknowledgeIncomingOffer(
        peerId: String,
        invite: GroupInvite,
        receivedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ) {
        val signingKeyPair = localIdentity.signingKeyPair
        val acknowledgement =
            groupMembershipPacketDataSource
                .createInviteReceived(
                    invite = invite,
                    receivedAtEpochMilliseconds = receivedAtEpochMilliseconds,
                    memberSigningKeyPair = signingKeyPair
                ).getOrThrow()
        pendingGroupPacketLocalDataSource.saveMessage(peerId, acknowledgement).getOrThrow()
    }

    private fun validateExistingIncoming(
        membership: GroupMembershipEntity,
        peerId: String,
        invite: GroupInvite
    ) {
        check(membership.perspective == GroupMembershipPerspectiveDto.MEMBER.name) {
            "Incoming membership offer conflicts with an owner-side handshake"
        }
        validateMembershipPacket(
            membership = membership,
            peerId = peerId,
            groupId = invite.groupId,
            challenge = invite.challenge
        )
    }

    private fun validateMembershipPacket(
        membership: GroupMembershipEntity,
        peerId: String,
        groupId: String,
        challenge: ByteArray
    ) {
        check(membership.groupId == groupId) { "Membership packet uses the wrong group" }
        check(membership.contactId == peerId) { "Membership packet came from the wrong peer" }
        check(membership.challenge.contentEquals(challenge)) {
            "Membership packet challenge does not match"
        }
    }

    private suspend fun requireMemberHandshake(sourceId: String): GroupMembershipEntity {
        val membership =
            requireNotNull(membershipStore.findBySourceInvitationId(sourceId)) {
                "Membership handshake was not found"
            }
        check(membership.perspective == GroupMembershipPerspectiveDto.MEMBER.name) {
            "Only member-side handshakes can be accepted or declined"
        }
        return membership
    }

    private suspend fun transition(
        sourceId: String,
        event: GroupMembershipEventDto,
        updatedAtEpochMilliseconds: Long
    ) {
        groupMembershipLock.withLock {
            val current =
                requireNotNull(membershipStore.findBySourceInvitationId(sourceId)) {
                    "Membership handshake was not found"
                }
            val nextStatus = GroupMembershipStatusMapper.transition(current.status, event)
            val updatedAt = maxOf(current.createdAtEpochMilliseconds, updatedAtEpochMilliseconds)
            val changed =
                membershipStore.updateStatus(
                    membershipId = current.membershipId,
                    expectedStatus = current.status,
                    newStatus = nextStatus.name,
                    updatedAt = updatedAt
                )
            check(changed == 1) { "Membership changed while it was updated" }
        }
    }

    private fun GroupMembershipEntity.toDomainHandshake(): MembershipHandshake =
        MembershipHandshake(
            sourceId = sourceInvitationId,
            groupId = groupId,
            peerId = contactId,
            createdAtEpochMilliseconds = createdAtEpochMilliseconds,
            updatedAtEpochMilliseconds = updatedAtEpochMilliseconds,
            status = MembershipStatus.valueOf(status),
            ownerEncryptionPublicKey = ownerEncryptionPublicKey?.copyOf(),
            ownerSigningPublicKey = ownerSigningPublicKey?.copyOf()
        )

    private fun String.canBeReplacedForFreshHandshake(): Boolean =
        this == GroupMembershipStatusDto.STAGED.name ||
            this == GroupMembershipStatusDto.FAILED.name ||
            this == GroupMembershipStatusDto.REMOVED.name ||
            this == GroupMembershipStatusDto.GROUP_DELETED.name

    private companion object {
        const val INVITE_PACKET_ID_PREFIX = "group-invite-"
    }
}
