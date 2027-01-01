package com.cbgm.sparrow.feature.membership.data.repository

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.data.database.entity.GroupSecurityStateEntity
import com.cbgm.sparrow.feature.membership.data.datasource.GroupConversationMembershipDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupIncomingActivationDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupIncomingDeletionDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupIncomingRemovalDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupIncomingWelcomeDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupMemberPhoneNumberDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupMembershipLifecycleDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupMembershipStoreDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupOwnerSecurityDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupReadyAcknowledgementDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupSecurityStoreDataSource
import com.cbgm.sparrow.feature.membership.data.dto.GROUP_LEFT_ROLE
import com.cbgm.sparrow.feature.membership.data.dto.GROUP_OWNER_ROLE
import com.cbgm.sparrow.feature.membership.data.dto.GroupLeaveRequirementDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipPerspectiveDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipStatusDto
import com.cbgm.sparrow.feature.membership.data.dto.isGroupAdminRole
import com.cbgm.sparrow.feature.membership.data.engine.GroupMembershipLock
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipStatusMapper
import com.cbgm.sparrow.feature.membership.data.mapper.toDomain
import com.cbgm.sparrow.feature.membership.domain.model.GroupAdministrationState
import com.cbgm.sparrow.feature.membership.domain.model.GroupCommittedMemberRemoval
import com.cbgm.sparrow.feature.membership.domain.model.GroupConversationMembershipSnapshot
import com.cbgm.sparrow.feature.membership.domain.model.GroupIncomingWelcomeAuthorization
import com.cbgm.sparrow.feature.membership.domain.model.GroupInvitationTarget
import com.cbgm.sparrow.feature.membership.domain.model.GroupLeaveRequirement
import com.cbgm.sparrow.feature.membership.domain.model.GroupLocalMembershipEnd
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberPhoneNumberUpdate
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberPromotionResult
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemovalReason
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemovalResult
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.model.GroupMessageMembershipAccess
import com.cbgm.sparrow.feature.membership.domain.model.GroupMetadataMessageSender
import com.cbgm.sparrow.feature.membership.domain.model.GroupMetadataSendContext
import com.cbgm.sparrow.feature.membership.domain.model.GroupTransportRoutingMember
import com.cbgm.sparrow.feature.membership.domain.model.GroupVerificationMemberKey
import com.cbgm.sparrow.feature.membership.domain.model.GroupVerificationMembership
import com.cbgm.sparrow.feature.membership.domain.model.GroupVerificationMembershipContext
import com.cbgm.sparrow.feature.membership.domain.model.GroupVerificationSecurityState
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity
import com.cbgm.sparrow.feature.membership.domain.model.MembershipVerificationSnapshot
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository
import com.cbgm.sparrow.protocol.packet.GroupConversationDeletedPacket
import com.cbgm.sparrow.protocol.packet.GroupLeaveRequestPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberActivatedPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberActivationAcknowledgementPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberPhoneNumberChangedPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberRemovedPacket
import com.cbgm.sparrow.protocol.packet.GroupReadyAcknowledgementPacket
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.transformLatest

internal class GroupMembershipRepositoryImpl(
    private val securityStore: GroupSecurityStoreDataSource,
    private val incomingWelcome: GroupIncomingWelcomeDataSource,
    private val readyAcknowledgement: GroupReadyAcknowledgementDataSource,
    private val incomingActivation: GroupIncomingActivationDataSource,
    private val incomingDeletion: GroupIncomingDeletionDataSource,
    private val incomingRemoval: GroupIncomingRemovalDataSource,
    private val operations: GroupMembershipLifecycleDataSource,
    private val membershipStore: GroupMembershipStoreDataSource,
    private val ownerSecurity: GroupOwnerSecurityDataSource,
    private val groupMembershipLock: GroupMembershipLock,
    private val conversationMembership: GroupConversationMembershipDataSource,
    private val memberPhoneNumber: GroupMemberPhoneNumberDataSource
) : GroupMembershipRepository {
    override fun observeConversationMembership(groupId: String): Flow<GroupConversationMembershipSnapshot> =
        conversationMembership.observeConversationMembership(groupId)

    override suspend fun getVerificationMembershipContext(groupId: String): Result<GroupVerificationMembershipContext> =
        safeSuspendCall(logFailure = false) {
            val security = securityStore.findState(groupId)
            val keys = security?.let { state ->
                securityStore.findMemberKeys(groupId, state.currentEpoch)
            }.orEmpty()
            val memberships = membershipStore.findByGroupId(groupId)
            GroupVerificationMembershipContext(
                security = security?.let { state ->
                    GroupVerificationSecurityState(
                        ownerContactId = state.ownerContactId,
                        isLocalAdmin = state.localRole.isGroupAdminRole()
                    )
                },
                memberKeys = keys.map { key ->
                    GroupVerificationMemberKey(
                        contactId = key.contactId,
                        encryptionPublicKey = key.encryptionPublicKey.copyOf(),
                        signingPublicKey = key.signingPublicKey.copyOf(),
                        isAdmin = key.role.isGroupAdminRole()
                    )
                },
                memberships = memberships.map { member ->
                    GroupVerificationMembership(
                        contactId = member.contactId,
                        sourceInvitationId = member.sourceInvitationId,
                        updatedAtEpochMilliseconds = member.updatedAtEpochMilliseconds,
                        isOwner = member.perspective == GroupMembershipPerspectiveDto.OWNER.name,
                        isActive = member.status == GroupMembershipStatusDto.ACTIVE.name,
                        isVisiblePending = member.status in setOf(
                            GroupMembershipStatusDto.STAGED.name,
                            GroupMembershipStatusDto.IDENTITY_READY.name,
                            GroupMembershipStatusDto.WELCOME_SENT.name
                        )
                    )
                }
            )
        }

    override suspend fun authorizeIncomingWelcome(
        groupId: String,
        senderContactId: String,
        packetId: String,
        epoch: Int
    ): Result<GroupIncomingWelcomeAuthorization?> = safeSuspendCall(logFailure = false) {
        incomingWelcome.authorize(groupId, senderContactId, packetId, epoch)
    }

    override suspend fun createGroupReadyAcknowledgement(
        groupId: String,
        epoch: Int,
        welcomePacketId: String,
        localIdentity: LocalGroupIdentity
    ): Result<GroupReadyAcknowledgementPacket> = safeSuspendCall(logFailure = false) {
        readyAcknowledgement.create(groupId, epoch, welcomePacketId, localIdentity = localIdentity)
    }

    override suspend fun completeIncomingWelcome(
        groupId: String,
        senderContactId: String,
        isFirstWelcome: Boolean,
        removedContactIds: Set<String>,
        persistedAt: Long
    ): Result<Unit> = safeSuspendCall(logFailure = false) {
        incomingWelcome.complete(groupId, senderContactId, isFirstWelcome, removedContactIds, persistedAt)
    }

    override suspend fun authorizeIncomingActivation(
        packet: GroupMemberActivatedPacket,
        ownerContactId: String,
        ownerSigningPublicKey: ByteArray,
        transportMode: String,
        localIdentity: LocalGroupIdentity
    ): Result<Boolean> = safeSuspendCall(logFailure = false) {
        incomingActivation.authorize(packet, ownerContactId, ownerSigningPublicKey, transportMode, localIdentity = localIdentity)
    }

    override suspend fun applyIncomingActivation(
        packet: GroupMemberActivatedPacket,
        ownerContactId: String,
        ownerSigningPublicKey: ByteArray,
        transportMode: String,
        memberContactId: String?,
        receivedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ): Result<Boolean> = safeSuspendCall(logFailure = false) {
        incomingActivation.apply(
            packet,
            ownerContactId,
            ownerSigningPublicKey,
            transportMode,
            memberContactId,
            receivedAtEpochMilliseconds,
            localIdentity = localIdentity
        )
    }

    override suspend fun createGroupActivationAcknowledgement(
        packet: GroupMemberActivatedPacket,
        acknowledgedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberActivationAcknowledgementPacket> = safeSuspendCall(logFailure = false) {
        incomingActivation.createAcknowledgement(packet, acknowledgedAtEpochMilliseconds, localIdentity = localIdentity)
    }

    override suspend fun authorizeIncomingGroupRemoval(
        packet: GroupMemberRemovedPacket,
        senderContactId: String,
        localIdentity: LocalGroupIdentity
    ): Result<Boolean> = safeSuspendCall(logFailure = false) {
        incomingRemoval.authorize(packet, senderContactId, localIdentity = localIdentity)
    }

    override suspend fun completeIncomingGroupRemoval(packet: GroupMemberRemovedPacket): Result<Unit> =
        safeSuspendCall(logFailure = false) { incomingRemoval.complete(packet) }

    override suspend fun authorizeIncomingGroupDeletion(
        packet: GroupConversationDeletedPacket,
        ownerContactId: String,
        ownerSigningPublicKey: ByteArray
    ): Result<Unit> = safeSuspendCall(logFailure = false) {
        incomingDeletion.authorize(packet, ownerContactId, ownerSigningPublicKey)
    }

    override suspend fun completeIncomingGroupDeletion(
        packet: GroupConversationDeletedPacket,
        ownerContactId: String
    ): Result<Unit> = safeSuspendCall(logFailure = false) {
        incomingDeletion.complete(packet, ownerContactId)
    }

    override suspend fun receiveReadyAcknowledgement(
        memberContactId: String,
        packet: GroupReadyAcknowledgementPacket,
        receivedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ): Result<Unit> = operations.receiveReadyAcknowledgement(memberContactId, packet, receivedAtEpochMilliseconds, localIdentity = localIdentity)

    override suspend fun receiveMemberActivationAcknowledgement(
        packet: GroupMemberActivationAcknowledgementPacket,
        acknowledgingContactId: String,
        transportMode: String,
        localIdentity: LocalGroupIdentity
    ): Result<Unit> = operations.receiveMemberActivationAcknowledgement(packet, acknowledgingContactId, transportMode, localIdentity = localIdentity)

    override suspend fun receiveLeaveRequest(
        memberContactId: String,
        packet: GroupLeaveRequestPacket,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberRemovalResult> = operations.receiveLeaveRequest(memberContactId, packet, context, localIdentity = localIdentity)

    override suspend fun announcePhoneNumber(
        phoneNumber: String,
        changedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ): Result<List<String>> = memberPhoneNumber.announcePhoneNumber(phoneNumber, changedAtEpochMilliseconds, localIdentity)

    override suspend fun updateOwnPhoneNumber(
        groupId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<Unit> = memberPhoneNumber.updateOwnPhoneNumber(groupId, context, localIdentity)

    override suspend fun receiveMemberPhoneNumber(
        memberContactId: String,
        packet: GroupMemberPhoneNumberChangedPacket,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberPhoneNumberUpdate?> =
        memberPhoneNumber.receiveMemberPhoneNumber(memberContactId, packet, context, localIdentity)

    override suspend fun resolveMetadataMessageSender(
        groupId: String,
        epoch: Int,
        signingPublicKey: ByteArray
    ): Result<GroupMetadataMessageSender> = safeSuspendCall(logFailure = false) {
        val state = securityStore.findState(groupId) ?: error("Group security state was not found")
        val isLocal = state.localSigningPublicKey.contentEquals(signingPublicKey)
        GroupMetadataMessageSender(
            isLocal = isLocal,
            memberContactId =
                if (isLocal) {
                    null
                } else {
                    securityStore.findMemberKeys(groupId, epoch)
                        .firstOrNull { it.signingPublicKey.contentEquals(signingPublicKey) }
                        ?.contactId
                }
        )
    }

    override suspend fun resolvePinnedSenderSigningKey(
        groupId: String,
        isMine: Boolean,
        senderContactId: String?
    ): Result<ByteArray?> = safeSuspendCall(logFailure = false) {
        val state = securityStore.findState(groupId) ?: error("Group security state was not found")
        if (isMine) {
            state.localSigningPublicKey.copyOf()
        } else {
            val contactId = requireNotNull(senderContactId) {
                "Incoming group message has no sender contact"
            }
            securityStore.findMemberKeys(groupId, state.currentEpoch)
                .firstOrNull { member -> member.contactId == contactId }
                ?.signingPublicKey
                ?.copyOf()
        }
    }

    override suspend fun resolveTransportEncryptionPublicKey(
        groupId: String,
        contactId: String,
        useLatestMemberKey: Boolean
    ): Result<ByteArray?> = safeSuspendCall(logFailure = false) {
        require(groupId.isNotBlank()) { "Group ID must not be blank" }
        require(contactId.isNotBlank()) { "Contact ID must not be blank" }
        val memberKey =
            if (useLatestMemberKey) {
                securityStore.findLatestMemberKey(groupId, contactId)
            } else {
                securityStore.findCurrentRemoteMemberKey(groupId, contactId)
            }
        memberKey?.encryptionPublicKey?.copyOf()
    }

    override suspend fun getCurrentTransportRoutingMembers(
        groupId: String
    ): Result<List<GroupTransportRoutingMember>?> = safeSuspendCall(logFailure = false) {
        require(groupId.isNotBlank()) { "Group ID must not be blank" }
        val state = securityStore.findState(groupId) ?: return@safeSuspendCall null
        securityStore.findMemberKeys(groupId, state.currentEpoch).map { member ->
            GroupTransportRoutingMember(
                contactId = member.contactId,
                signingPublicKey = member.signingPublicKey.copyOf()
            )
        }
    }

    override suspend fun getAllCurrentTransportRoutingMembers(): Result<List<GroupTransportRoutingMember>> =
        safeSuspendCall(logFailure = false) {
            securityStore.findAllCurrentMemberKeys().map { member ->
                GroupTransportRoutingMember(
                    contactId = member.contactId,
                    signingPublicKey = member.signingPublicKey.copyOf()
                )
            }
        }

    override suspend fun findCurrentEpoch(groupId: String): Result<Int?> = safeSuspendCall(logFailure = false) {
        securityStore.findState(groupId)?.currentEpoch
    }

    override suspend fun getCurrentEpoch(groupId: String): Result<Int> = safeSuspendCall(logFailure = false) {
        securityStore.findState(groupId)?.currentEpoch
            ?: error("Group security state was not found")
    }

    override suspend fun inspectMessageAccess(groupId: String): Result<GroupMessageMembershipAccess> = safeSuspendCall(logFailure = false) {
        val memberships = membershipStore.findByGroupId(groupId)
        GroupMessageMembershipAccess(
            isJoinPending = memberships.any { member ->
                member.perspective == GroupMembershipPerspectiveDto.MEMBER.name &&
                    member.status in setOf(
                        GroupMembershipStatusDto.STAGED.name,
                        GroupMembershipStatusDto.JOIN_REQUEST_SENT.name,
                        GroupMembershipStatusDto.WAITING_FOR_ACTIVATION.name
                    )
            },
            isLeavePending = memberships.any { it.status == GroupMembershipStatusDto.LEAVE_REQUESTED.name },
            isDeleted = memberships.any { it.status == GroupMembershipStatusDto.GROUP_DELETED.name },
            hasCurrentMembership = memberships.any {
                it.status != GroupMembershipStatusDto.REMOVED.name &&
                    it.status != GroupMembershipStatusDto.GROUP_DELETED.name
            }
        )
    }

    override suspend fun inspectInvitationTarget(groupId: String): Result<GroupInvitationTarget> = safeSuspendCall(logFailure = false) {
        val securityState = securityStore.findState(groupId)
        GroupInvitationTarget(
            pendingInviterContactIds = membershipStore.findByGroupId(groupId)
                .filter { membership ->
                    membership.perspective == GroupMembershipPerspectiveDto.MEMBER.name &&
                        membership.status in PENDING_JOIN_STATUSES
                }
                .mapTo(mutableSetOf()) { membership -> membership.contactId },
            hasLiveMembership = securityState != null && securityState.localRole != GROUP_LEFT_ROLE
        )
    }

    override suspend fun wasGroupDeleted(groupId: String): Result<Boolean> = safeSuspendCall(logFailure = false) {
        membershipStore.findByGroupId(groupId).any {
            it.status == GroupMembershipStatusDto.GROUP_DELETED.name
        }
    }

    override suspend fun authorizeMetadataSend(
        groupId: String,
        localSigningPublicKey: ByteArray,
        action: String,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMetadataSendContext> = safeSuspendCall(logFailure = false) {
        val state = securityStore.findState(groupId)
            ?: recoverPendingOwnerEpoch(groupId, localSigningPublicKey, localIdentity = localIdentity)
        check(state.localRole.isGroupAdminRole()) { "Only a group admin may change the $action" }
        check(state.localSigningPublicKey.contentEquals(localSigningPublicKey)) {
            "Local admin signing key does not match the group security state"
        }
        GroupMetadataSendContext(
            epoch = state.currentEpoch,
            recipientContactIds = securityStore.findMemberKeys(groupId, state.currentEpoch)
                .asSequence()
                .filterNot { it.signingPublicKey.contentEquals(localSigningPublicKey) }
                .map { it.contactId }
                .filter(String::isNotBlank)
                .toSet()
        )
    }

    /** Migration for groups created by older builds before owner epochs existed.
     * Only an owner with exclusively pre-welcome memberships can be repaired;
     * never synthesize a new key for an existing/previously active group.
     */
    private suspend fun recoverPendingOwnerEpoch(
        groupId: String,
        localSigningPublicKey: ByteArray,
        localIdentity: LocalGroupIdentity
    ): GroupSecurityStateEntity =
        groupMembershipLock.withLock {
            securityStore.findState(groupId)?.let { return@withLock it }
            val rows = membershipStore.findByGroupId(groupId)
            check(
                rows.isNotEmpty() && rows.all {
                    it.perspective == GroupMembershipPerspectiveDto.OWNER.name &&
                        it.status in setOf(
                            GroupMembershipStatusDto.STAGED.name,
                            GroupMembershipStatusDto.IDENTITY_READY.name
                        )
                }
            ) { "Cannot reconstruct a group epoch after membership activation" }
            val signingKeyPair = localIdentity.signingKeyPair
            check(signingKeyPair.publicKey.contentEquals(localSigningPublicKey)) {
                "Local group signing identity does not match"
            }
            ownerSecurity.initializeOwnedGroup(
                groupId = groupId,
                createdAtEpochMilliseconds = rows.minOf { it.createdAtEpochMilliseconds },
                localSigningKeyPair = signingKeyPair
            ).getOrThrow()
            requireNotNull(securityStore.findState(groupId)) {
                "Owner group security initialization did not persist"
            }
        }

    override suspend fun authorizeMetadataReceive(
        groupId: String,
        epoch: Int,
        contactId: String,
        adminSigningPublicKey: ByteArray,
        action: String
    ): Result<Boolean> = safeSuspendCall(logFailure = false) {
        val state = securityStore.findState(groupId) ?: error("Group security state was not found")
        if (epoch < state.currentEpoch) return@safeSuspendCall false
        check(epoch == state.currentEpoch) { "Group $action update belongs to a future group epoch" }
        check(
            securityStore.findMemberKeys(groupId, epoch).any { member ->
                member.contactId == contactId &&
                    member.role.isGroupAdminRole() &&
                    member.signingPublicKey.contentEquals(adminSigningPublicKey)
            }
        ) { "Group $action update was not signed by an active group admin" }
        true
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeAdministration(groupId: String): Flow<GroupAdministrationState> =
        combine(
            securityStore.observeState(groupId),
            securityStore.observeCurrentMemberKeys(groupId)
        ) { securityState, memberKeys ->
            securityState to memberKeys
        }.transformLatest { (securityState, memberKeys) ->
            if (securityState == null || securityState.localRole == GROUP_LEFT_ROLE) {
                emit(GroupAdministrationState())
                return@transformLatest
            }

            val currentMembers = memberKeys.mapTo(mutableSetOf()) { memberKey -> memberKey.contactId }
            val currentAdmins =
                memberKeys
                    .filter { memberKey -> memberKey.role.isGroupAdminRole() }
                    .mapTo(mutableSetOf()) { memberKey -> memberKey.contactId }

            val localIsAdmin = securityState.localRole.isGroupAdminRole()
            val leaveRequirement =
                GroupMembershipStatusMapper.leaveRequirement(
                    isLocalAdmin = localIsAdmin,
                    currentMemberContactIds = currentMembers,
                    currentAdminContactIds = currentAdmins
                )
            emit(
                GroupAdministrationState(
                    isLocalAdmin = localIsAdmin,
                    adminContactIds = currentAdmins,
                    currentMemberContactIds = currentMembers,
                    promotableContactIds =
                        currentMembers.filterTo(mutableSetOf()) { contactId ->
                            contactId !in currentAdmins
                        },
                    requiresPromotionBeforeLeave =
                        leaveRequirement is GroupLeaveRequirementDto.PromoteAdminFirst,
                    activeMemberCount = currentMembers.size + 1
                )
            )
        }

    override fun observeVerificationSnapshot(groupId: String): Flow<MembershipVerificationSnapshot> =
        combine(
            securityStore.observeState(groupId),
            membershipStore.observeByGroupId(groupId)
        ) { securityState, memberships ->
            val isSecurityAdmin = securityState?.localRole?.isGroupAdminRole() == true
            val member = memberships.singleOrNull { membership ->
                membership.perspective == GroupMembershipPerspectiveDto.MEMBER.name
            }
            MembershipVerificationSnapshot(
                hasSecurityState = securityState != null,
                isSecurityAdmin = isSecurityAdmin,
                isSecurityMemberActive = securityState != null && securityState.localRole != GROUP_LEFT_ROLE,
                hasOwnerMembership = memberships.any { membership ->
                    membership.perspective == GroupMembershipPerspectiveDto.OWNER.name
                },
                securityOwnerContactId = securityState?.ownerContactId,
                memberContactId = member?.contactId,
                memberInvitationId = member?.sourceInvitationId,
                isMemberLeavePending = member?.status == GroupMembershipStatusDto.LEAVE_REQUESTED.name,
                isSecurityOwner = securityState?.localRole == GROUP_OWNER_ROLE
            )
        }

    /**
     * The removal committed the rotation without the member and marked the owner-side membership REMOVED. A
     * member another admin invited has no such row; its removal shows only as its absence from the current epoch.
     */
    override suspend fun findCommittedRemoval(
        groupId: String,
        contactId: String
    ): Result<GroupCommittedMemberRemoval?> = safeSuspendCall(logFailure = false) {
        require(groupId.isNotBlank()) { "Group ID must not be blank" }
        require(contactId.isNotBlank()) { "Contact ID must not be blank" }
        val state = securityStore.findState(groupId)
        if (state == null || !state.localRole.isGroupAdminRole()) return@safeSuspendCall null
        if (securityStore.findCurrentRemoteMemberKey(groupId, contactId) != null) return@safeSuspendCall null
        val membership =
            membershipStore.findByGroupContactAndPerspective(
                groupId = groupId,
                contactId = contactId,
                perspective = GroupMembershipPerspectiveDto.OWNER.name
            )
        if (membership != null && membership.status != GroupMembershipStatusDto.REMOVED.name) return@safeSuspendCall null
        GroupCommittedMemberRemoval(
            result = GroupMemberRemovalResult(
                groupId = groupId,
                contactId = contactId,
                epoch = state.currentEpoch,
                eventId = membership?.sourceInvitationId ?: "member-$contactId",
                updatedAtEpochMilliseconds =
                    membership?.updatedAtEpochMilliseconds ?: SystemClock.nowEpochMilliseconds(),
                reason = GroupMemberRemovalReason.REMOVED
            ),
            isRecorded = membership != null
        )
    }

    override suspend fun removeMember(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberRemovalResult> = operations.removeMember(groupId, contactId, context, localIdentity = localIdentity)

    override suspend fun promoteMember(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberPromotionResult> = operations.promoteMember(groupId, contactId, context, localIdentity = localIdentity)

    override suspend fun rotateAfterAdminLeft(
        groupId: String,
        expectedEpoch: Int,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<Unit> = operations.rotateAfterAdminLeft(groupId, expectedEpoch, context, localIdentity = localIdentity)

    override suspend fun transferAdminAndLeave(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupLocalMembershipEnd> = operations.transferAdminAndLeave(groupId, contactId, context, localIdentity = localIdentity).map { it.toDomain() }

    override suspend fun getLeaveRequirement(groupId: String): Result<GroupLeaveRequirement> =
        safeSuspendCall(logFailure = false) {
            require(groupId.isNotBlank()) { "Group ID must not be blank" }
            val securityState = securityStore.findState(groupId)
            if (securityState == null || !securityState.localRole.isGroupAdminRole()) {
                return@safeSuspendCall GroupLeaveRequirement.CanLeave
            }

            val memberKeys =
                securityStore.findMemberKeys(
                    groupId = groupId,
                    epoch = securityState.currentEpoch
                )
            val currentMembers = memberKeys.mapTo(mutableSetOf()) { memberKey -> memberKey.contactId }
            val currentAdmins =
                memberKeys
                    .filter { memberKey -> memberKey.role.isGroupAdminRole() }
                    .mapTo(mutableSetOf()) { memberKey -> memberKey.contactId }

            GroupMembershipStatusMapper
                .leaveRequirement(
                    isLocalAdmin = true,
                    currentMemberContactIds = currentMembers,
                    currentAdminContactIds = currentAdmins
                ).toDomain()
        }

    override suspend fun leave(
        groupId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupLocalMembershipEnd> = operations.leaveGroup(groupId, context, localIdentity = localIdentity).map { it.toDomain() }

    override suspend fun delete(
        groupId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<Long> = operations.deleteGroupConversation(groupId, context, localIdentity = localIdentity)
}

/** Member-side statuses of an invitation the local user has not completed yet. */
private val PENDING_JOIN_STATUSES =
    setOf(
        GroupMembershipStatusDto.STAGED.name,
        GroupMembershipStatusDto.JOIN_REQUEST_SENT.name,
        GroupMembershipStatusDto.WAITING_FOR_ACTIVATION.name
    )
