package com.cbgm.sparrow.feature.membership.data.engine

import com.cbgm.sparrow.core.crypto.key.LocalEncryptionKeyPair
import com.cbgm.sparrow.core.packet.GroupMemberRemovedPacket
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.data.database.entity.GroupMemberKeyEntity
import com.cbgm.sparrow.data.database.entity.GroupSecurityStateEntity
import com.cbgm.sparrow.feature.membership.data.datasource.GroupKeyLocalDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupSecurityStoreDataSource
import com.cbgm.sparrow.feature.membership.data.dto.isGroupAdminRole
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipPayloadMapper
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcome
import com.cbgm.sparrow.feature.membership.domain.model.OpenedGroupWelcomeDto
import com.cbgm.sparrow.feature.membership.domain.policy.ConcurrentGroupEpochPolicy
import com.cbgm.sparrow.feature.messaging.domain.model.IncomingMessageRejectedException

internal class GroupWelcomeSecurity(
    private val groupCrypto: GroupCrypto,
    private val groupMembershipPayloadMapper: GroupMembershipPayloadMapper,
    private val groupSecurityStore: GroupSecurityStoreDataSource,
    private val groupKeyLocalDataSource: GroupKeyLocalDataSource
) {
    suspend fun openWelcome(
        welcome: GroupWelcome,
        senderContactId: String,
        expectedOwnerEncryptionPublicKey: ByteArray,
        expectedOwnerSigningPublicKey: ByteArray,
        localEncryptionKeyPair: LocalEncryptionKeyPair,
        localSigningPublicKey: ByteArray
    ): Result<OpenedGroupWelcomeDto> =
        safeSuspendCall {
            val existingState = groupSecurityStore.findState(welcome.groupId)
            if (existingState == null) {
                check(welcome.epoch >= INITIAL_EPOCH) {
                    "Group welcome epoch must be at least $INITIAL_EPOCH"
                }
            } else {
                check(
                    welcome.epoch == existingState.currentEpoch ||
                        welcome.epoch == existingState.currentEpoch + 1
                ) {
                    "Group welcome epoch must repeat the current epoch or advance it by one"
                }
                // Another admin's version of the installed epoch is checked against the epoch both started from.
                val authority =
                    groupSecurityStore.findAuthorityKey(welcome.groupId, welcome.epoch, existingState.currentEpoch, senderContactId)
                        ?: error("Group update sender is not part of the current epoch")
                check(authority.role.isGroupAdminRole()) {
                    "Group update sender is not an admin"
                }
                check(authority.signingPublicKey.contentEquals(expectedOwnerSigningPublicKey)) {
                    "Group admin signing key changed during the epoch update"
                }
                check(existingState.localSigningPublicKey.contentEquals(localSigningPublicKey)) {
                    "Local signing identity changed during the epoch update"
                }
            }
            check(
                welcome.members.all { member ->
                    member.encryptionPublicKey.isNotEmpty() && member.signingPublicKey.isNotEmpty()
                }
            ) {
                "Secure group members must all have public keys"
            }

            check(welcome.members.any { member -> member.role.isGroupAdminRole() }) {
                "Group welcome must contain at least one admin"
            }
            if (existingState == null) {
                val authority =
                    welcome.members.singleOrNull { member ->
                        member.signingPublicKey.contentEquals(expectedOwnerSigningPublicKey)
                    } ?: error("Authenticated group admin is missing from the group welcome")
                check(authority.role.isGroupAdminRole()) {
                    "Group welcome signer is not an admin"
                }
                check(authority.encryptionPublicKey.contentEquals(expectedOwnerEncryptionPublicKey)) {
                    "Group admin encryption key does not match the authenticated contact"
                }
            }

            groupCrypto
                .verify(
                    payload = groupMembershipPayloadMapper.encodeWelcome(welcome),
                    signature = welcome.ownerSignature,
                    signingPublicKey = expectedOwnerSigningPublicKey
                ).getOrThrow()

            val contested = existingState?.isContestedBy(welcome, expectedOwnerSigningPublicKey) == true
            if (existingState != null && welcome.epoch == existingState.currentEpoch && !contested) {
                check(
                    existingState.welcomePacketId == welcome.packetId &&
                        existingState.localSigningPublicKey.contentEquals(localSigningPublicKey)
                ) {
                    "Group welcome conflicts with existing security state"
                }
            }

            check(
                welcome.members.any { member ->
                    member.signingPublicKey.contentEquals(localSigningPublicKey) &&
                        member.encryptionPublicKey.contentEquals(localEncryptionKeyPair.publicKey)
                }
            ) {
                "Local identity is not a member of this group"
            }

            val groupKey =
                if (existingState == null || welcome.epoch > existingState.currentEpoch || contested) {
                    groupCrypto
                        .unwrapGroupKey(
                            wrappedGroupKey = welcome.wrappedGroupKey,
                            localEncryptionPublicKey = localEncryptionKeyPair.publicKey,
                            localEncryptionPrivateKey = localEncryptionKeyPair.privateKey
                        ).getOrThrow()
                } else {
                    groupKeyLocalDataSource
                        .load(welcome.groupId, welcome.epoch)
                        ?: error("Existing group key was not found")
                }

            OpenedGroupWelcomeDto(
                welcome = welcome,
                groupKey = groupKey,
                replacesContestedEpoch = contested,
                dropsLocalChange = contested && existingState.epochSignerSigningPublicKey.contentEquals(localSigningPublicKey)
            )
        }

    /**
     * Another admin's version of the installed epoch. The losing version is refused, like any rejected welcome,
     * so it is dropped instead of retried; the winning one replaces the installed epoch.
     */
    private fun GroupSecurityStateEntity.isContestedBy(welcome: GroupWelcome, signer: ByteArray): Boolean {
        val installedSigner = epochSignerSigningPublicKey ?: return false
        if (welcome.epoch != currentEpoch || installedSigner.contentEquals(signer)) return false
        if (!ConcurrentGroupEpochPolicy.replacesInstalled(signer, installedSigner)) {
            throw IncomingMessageRejectedException("Another admin's change to this group epoch takes precedence")
        }
        return true
    }

    suspend fun persistJoinedGroup(
        openedWelcome: OpenedGroupWelcomeDto,
        ownerContactId: String,
        authoritySigningPublicKey: ByteArray,
        localSigningPublicKey: ByteArray,
        memberKeys: List<GroupMemberKeyEntity>,
        receivedAtEpochMilliseconds: Long
    ): Result<Unit> =
        safeSuspendCall {
            val welcome = openedWelcome.welcome
            val localMember =
                welcome.members.single { member ->
                    member.signingPublicKey.contentEquals(localSigningPublicKey)
                }
            val authority =
                welcome.members.firstOrNull { member ->
                    member.signingPublicKey.contentEquals(authoritySigningPublicKey)
                }
            val authorityLeft =
                authority == null &&
                    welcome.membershipChange?.reason == GroupMemberRemovedPacket.REASON_MEMBER_LEFT &&
                    welcome.membershipChange?.memberSigningPublicKey.contentEquals(authoritySigningPublicKey)
            check(authority?.role?.isGroupAdminRole() == true || authorityLeft) {
                "Group welcome authority is not an admin"
            }

            groupKeyLocalDataSource
                .save(
                    groupId = welcome.groupId,
                    epoch = welcome.epoch,
                    groupKey = openedWelcome.groupKey
                )

            val existingState = groupSecurityStore.findState(welcome.groupId)
            val joinedState =
                GroupSecurityStateEntity(
                    groupId = welcome.groupId,
                    currentEpoch = welcome.epoch,
                    welcomePacketId = welcome.packetId,
                    ownerContactId = ownerContactId,
                    ownerSigningPublicKey = authority?.signingPublicKey?.copyOf() ?: authoritySigningPublicKey.copyOf(),
                    localSigningPublicKey = localSigningPublicKey.copyOf(),
                    localRole = localMember.role,
                    updatedAtEpochMilliseconds = receivedAtEpochMilliseconds,
                    epochSignerSigningPublicKey = authoritySigningPublicKey.copyOf()
                )
            if (openedWelcome.replacesContestedEpoch) {
                groupSecurityStore.replaceContestedEpoch(state = joinedState, memberKeys = memberKeys)
            } else if (existingState == null || welcome.epoch > existingState.currentEpoch) {
                groupSecurityStore.replaceCurrentEpoch(
                    state = joinedState,
                    memberKeys = memberKeys
                )
            } else {
                check(
                    existingState.currentEpoch == joinedState.currentEpoch &&
                        existingState.welcomePacketId == joinedState.welcomePacketId &&
                        existingState.ownerContactId == joinedState.ownerContactId &&
                        existingState.localSigningPublicKey.contentEquals(joinedState.localSigningPublicKey) &&
                        existingState.localRole == joinedState.localRole
                ) {
                    "Repeated group welcome conflicts with the installed group state"
                }
                groupSecurityStore.upsertMemberKeys(memberKeys)
            }

            // The previous epoch's key stays for messages that were sent just before the change.
            if (welcome.epoch > INITIAL_EPOCH) {
                groupKeyLocalDataSource
                    .deleteBefore(
                        groupId = welcome.groupId,
                        epoch = welcome.epoch - 1
                    )
            }
        }

    private companion object {
        const val INITIAL_EPOCH = 1
    }
}
