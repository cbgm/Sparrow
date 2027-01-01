package com.cbgm.sparrow.feature.membership.data.repository

import com.cbgm.sparrow.core.util.id.IdGenerator
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.data.database.entity.GroupMembershipEntity
import com.cbgm.sparrow.feature.membership.data.datasource.GroupMembershipPacketDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupMembershipStoreDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupOwnerWelcomeDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupSecurityStoreDataSource
import com.cbgm.sparrow.feature.membership.data.dto.GROUP_LEFT_ROLE
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipEventDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipPerspectiveDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipStatusDto
import com.cbgm.sparrow.feature.membership.data.engine.GroupMembershipLock
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipStatusMapper
import com.cbgm.sparrow.feature.membership.data.mapper.toMembershipResult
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
import com.cbgm.sparrow.feature.membership.domain.model.StartedMembershipHandshake
import com.cbgm.sparrow.feature.membership.domain.repository.MembershipRepository
import com.cbgm.sparrow.feature.messaging.domain.usecase.EnqueueProtocolPacketUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.FindProtocolOutboxItemUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ResendProtocolPacketUseCase
import com.cbgm.sparrow.protocol.codec.invoke
import com.cbgm.sparrow.protocol.packet.GroupInviteDeclinedPacket
import com.cbgm.sparrow.protocol.packet.GroupInvitePacket
import com.cbgm.sparrow.protocol.packet.GroupInviteReceivedPacket
import com.cbgm.sparrow.protocol.packet.GroupJoinRequestPacket
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class MembershipRepositoryImpl(
    private val membershipStore: GroupMembershipStoreDataSource,
    private val groupMembershipLock: GroupMembershipLock,
    private val groupMembershipPacketDataSource: GroupMembershipPacketDataSource,
    private val enqueueProtocolPacket: EnqueueProtocolPacketUseCase,
    private val findProtocolOutboxItem: FindProtocolOutboxItemUseCase,
    private val resendProtocolPacket: ResendProtocolPacketUseCase,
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
            resendPendingHandshake(groupId, peerId, now)?.let { return@safeSuspendCall it }

            val sourceId = IdGenerator.generate(prefix = MembershipSourceIds.PREFIX)
            val expiresAt = now + MembershipHandshake.VALIDITY_MILLISECONDS
            val localPublicIdentity = localIdentity.publicIdentity
            val signingKeyPair = localIdentity.signingKeyPair
            val packet =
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
                challenge = packet.challenge,
                createdAtEpochMilliseconds = now
            )

            enqueueProtocolPacket(peerId, packet).getOrElse { error ->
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

    override suspend fun inspectIncomingOffer(
        peerId: String,
        packet: GroupInvitePacket
    ): Result<IncomingMembershipOffer> =
        safeSuspendCall(logFailure = false) {
            require(peerId.isNotBlank()) { "Peer ID must not be blank" }
            groupMembershipPacketDataSource.verifyInvite(packet).getOrThrow()
            IncomingMembershipOffer(
                sourceId = packet.invitationId,
                groupId = packet.groupId,
                peerId = peerId,
                title = packet.title,
                createdAtEpochMilliseconds = packet.createdAtEpochMilliseconds,
                expiresAtEpochMilliseconds = packet.expiresAtEpochMilliseconds,
                ownerEncryptionPublicKey = packet.ownerEncryptionPublicKey.copyOf(),
                ownerSigningPublicKey = packet.ownerSigningPublicKey.copyOf()
            )
        }

    override suspend fun receiveIncomingOffer(
        peerId: String,
        packet: GroupInvitePacket,
        receivedAtEpochMilliseconds: Long,
        shouldStage: Boolean,
        localIdentity: LocalGroupIdentity
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            groupMembershipPacketDataSource.verifyInvite(packet).getOrThrow()
            val existing = membershipStore.findBySourceInvitationId(packet.invitationId)
            if (existing != null) {
                validateExistingIncoming(existing, peerId, packet)
                acknowledgeIncomingOffer(peerId, packet, receivedAtEpochMilliseconds, localIdentity = localIdentity)
                return@safeSuspendCall
            }

            if (shouldStage) {
                stageMemberHandshake(
                    peerId = peerId,
                    packet = packet,
                    receivedAtEpochMilliseconds = receivedAtEpochMilliseconds
                )
            }

            acknowledgeIncomingOffer(peerId, packet, receivedAtEpochMilliseconds, localIdentity = localIdentity)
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
            val packet =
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

            enqueueProtocolPacket(membership.contactId, packet).getOrElse { error ->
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
            val packet =
                groupMembershipPacketDataSource
                    .createDecline(
                        invitationId = membership.sourceInvitationId,
                        groupId = membership.groupId,
                        challenge = membership.challenge,
                        memberSigningKeyPair = signingKeyPair
                    ).getOrThrow()
            enqueueProtocolPacket(membership.contactId, packet).getOrThrow()
            membershipStore.deleteBySourceInvitationId(sourceId)
        }

    override suspend fun receiveOfferReceipt(
        peerId: String,
        packet: GroupInviteReceivedPacket
    ): Result<MembershipSigningProof?> =
        safeSuspendCall(logFailure = false) {
            val membership = membershipStore.findBySourceInvitationId(packet.invitationId)
                ?: return@safeSuspendCall null
            check(membership.perspective == GroupMembershipPerspectiveDto.OWNER.name) {
                "Membership receipt does not belong to an owner-side handshake"
            }
            validateMembershipPacket(
                membership = membership,
                peerId = peerId,
                groupId = packet.groupId,
                challenge = packet.challenge
            )
            groupMembershipPacketDataSource.verifyInviteReceived(packet).getOrThrow()
            MembershipSigningProof(
                sourceId = membership.sourceInvitationId,
                groupId = membership.groupId,
                peerId = peerId,
                signingPublicKey = packet.memberSigningPublicKey.copyOf()
            )
        }

    override suspend fun receiveDecline(
        peerId: String,
        packet: GroupInviteDeclinedPacket
    ): Result<MembershipDeclineResult?> =
        safeSuspendCall(logFailure = false) {
            val membership = membershipStore.findBySourceInvitationId(packet.invitationId)
                ?: return@safeSuspendCall null
            validateMembershipPacket(
                membership = membership,
                peerId = peerId,
                groupId = packet.groupId,
                challenge = packet.challenge
            )
            groupMembershipPacketDataSource.verifyDecline(packet).getOrThrow()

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
                signingPublicKey = packet.memberSigningPublicKey.copyOf(),
                disposition = disposition
            )
        }

    override suspend fun receiveJoinRequest(
        peerId: String,
        packet: GroupJoinRequestPacket
    ): Result<MembershipJoinRequest?> =
        safeSuspendCall(logFailure = false) {
            val membership = membershipStore.findBySourceInvitationId(packet.invitationId)
                ?: return@safeSuspendCall null
            validateMembershipPacket(
                membership = membership,
                peerId = peerId,
                groupId = packet.groupId,
                challenge = packet.challenge
            )
            groupMembershipPacketDataSource.verifyJoinRequest(packet).getOrThrow()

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
                memberEncryptionPublicKey = packet.memberEncryptionPublicKey.copyOf(),
                memberSigningPublicKey = packet.memberSigningPublicKey.copyOf(),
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
            // authenticated owner epoch and enqueue a signed welcome before the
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

    private suspend fun resendPendingHandshake(
        groupId: String,
        peerId: String,
        now: Long
    ): StartedMembershipHandshake? {
        val membership =
            membershipStore.findByGroupContactAndPerspective(
                groupId = groupId,
                contactId = peerId,
                perspective = GroupMembershipPerspectiveDto.OWNER.name
            ) ?: return null
        if (membership.status != GroupMembershipStatusDto.STAGED.name) return null

        val packetId = INVITE_PACKET_ID_PREFIX + membership.sourceInvitationId
        val queuedPacket = findProtocolOutboxItem(packetId).getOrThrow()
        val expiresAt =
            queuedPacket?.expiresAtEpochMilliseconds
                ?: (membership.createdAtEpochMilliseconds + MembershipHandshake.VALIDITY_MILLISECONDS)
        if (queuedPacket == null || now > expiresAt) {
            membershipStore.deleteBySourceInvitationId(membership.sourceInvitationId)
            return null
        }

        resendProtocolPacket(packetId).getOrThrow()
        return StartedMembershipHandshake(
            sourceId = membership.sourceInvitationId,
            groupId = membership.groupId,
            peerId = membership.contactId,
            createdAtEpochMilliseconds = membership.createdAtEpochMilliseconds,
            expiresAtEpochMilliseconds = expiresAt
        )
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
        packet: GroupInvitePacket,
        receivedAtEpochMilliseconds: Long
    ) {
        groupMembershipLock.withLock {
            // Original group flow: a *new, verified* invitation starts a new local
            // membership after the previous one was left. The retired security state
            // must not make its welcome look like an update of the old membership.
            // Never clear a live group, or clear a retired group for a stale invite.
            val retired = securityStore.findState(packet.groupId)
            if (retired?.localRole == GROUP_LEFT_ROLE) {
                check(packet.createdAtEpochMilliseconds > retired.updatedAtEpochMilliseconds) {
                    "Group re-invitation predates local membership retirement"
                }
            }
            membershipStore.replaceForGroupAndContact(
                GroupMembershipEntity(
                    membershipId = IdGenerator.generate(prefix = "group-membership"),
                    sourceInvitationId = packet.invitationId,
                    groupId = packet.groupId,
                    contactId = peerId,
                    perspective = GroupMembershipPerspectiveDto.MEMBER.name,
                    status = GroupMembershipStatusDto.STAGED.name,
                    challenge = packet.challenge.copyOf(),
                    ownerEncryptionPublicKey = packet.ownerEncryptionPublicKey.copyOf(),
                    ownerSigningPublicKey = packet.ownerSigningPublicKey.copyOf(),
                    createdAtEpochMilliseconds = packet.createdAtEpochMilliseconds,
                    updatedAtEpochMilliseconds =
                        maxOf(packet.createdAtEpochMilliseconds, receivedAtEpochMilliseconds)
                )
            )
            if (retired?.localRole == GROUP_LEFT_ROLE) {
                securityStore.deleteGroup(packet.groupId)
            }
        }
    }

    private suspend fun acknowledgeIncomingOffer(
        peerId: String,
        packet: GroupInvitePacket,
        receivedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ) {
        val signingKeyPair = localIdentity.signingKeyPair
        val acknowledgement =
            groupMembershipPacketDataSource
                .createInviteReceived(
                    invite = packet,
                    receivedAtEpochMilliseconds = receivedAtEpochMilliseconds,
                    memberSigningKeyPair = signingKeyPair
                ).getOrThrow()
        enqueueProtocolPacket(peerId, acknowledgement).getOrThrow()
    }

    private fun validateExistingIncoming(
        membership: GroupMembershipEntity,
        peerId: String,
        packet: GroupInvitePacket
    ) {
        check(membership.perspective == GroupMembershipPerspectiveDto.MEMBER.name) {
            "Incoming membership offer conflicts with an owner-side handshake"
        }
        validateMembershipPacket(
            membership = membership,
            peerId = peerId,
            groupId = packet.groupId,
            challenge = packet.challenge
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
