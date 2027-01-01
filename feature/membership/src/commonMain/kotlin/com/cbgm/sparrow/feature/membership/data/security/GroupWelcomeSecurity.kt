package com.cbgm.sparrow.feature.membership.data.security

import com.cbgm.sparrow.core.crypto.key.LocalEncryptionKeyPair
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.data.database.entity.GroupMemberKeyEntity
import com.cbgm.sparrow.data.database.entity.GroupSecurityStateEntity
import com.cbgm.sparrow.feature.membership.crypto.GroupCrypto
import com.cbgm.sparrow.feature.membership.crypto.GroupKeyStore
import com.cbgm.sparrow.feature.membership.data.datasource.GroupSecurityStoreDataSource
import com.cbgm.sparrow.feature.membership.data.model.isGroupAdminRole
import com.cbgm.sparrow.feature.membership.domain.model.OpenedGroupWelcomeDto
import com.cbgm.sparrow.feature.membership.domain.policy.ConcurrentGroupEpochPolicy
import com.cbgm.sparrow.feature.messaging.domain.model.IncomingMessageRejectedException
import com.cbgm.sparrow.protocol.packet.GroupCreatedPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberRemovedPacket
import com.cbgm.sparrow.protocol.packet.GroupProtocolPayloadEncoder

internal class GroupWelcomeSecurity(
    private val groupCrypto: GroupCrypto,
    private val payloadEncoder: GroupProtocolPayloadEncoder,
    private val groupSecurityStore: GroupSecurityStoreDataSource,
    private val groupKeyDataSource: GroupKeyStore
) {
    suspend fun openWelcome(
        packet: GroupCreatedPacket,
        senderContactId: String,
        expectedOwnerEncryptionPublicKey: ByteArray,
        expectedOwnerSigningPublicKey: ByteArray,
        localEncryptionKeyPair: LocalEncryptionKeyPair,
        localSigningPublicKey: ByteArray
    ): Result<OpenedGroupWelcomeDto> =
        safeSuspendCall {
            val existingState = groupSecurityStore.findState(packet.groupId)
            if (existingState == null) {
                check(packet.epoch >= INITIAL_EPOCH) {
                    "Group welcome epoch must be at least $INITIAL_EPOCH"
                }
            } else {
                check(
                    packet.epoch == existingState.currentEpoch ||
                        packet.epoch == existingState.currentEpoch + 1
                ) {
                    "Group welcome epoch must repeat the current epoch or advance it by one"
                }
                // Another admin's version of the installed epoch is checked against the epoch both started from.
                val authority =
                    groupSecurityStore.findAuthorityKey(packet.groupId, packet.epoch, existingState.currentEpoch, senderContactId)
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
                packet.members.all { member ->
                    member.encryptionPublicKey.isNotEmpty() && member.signingPublicKey.isNotEmpty()
                }
            ) {
                "Secure group members must all have public keys"
            }

            check(packet.members.any { member -> member.role.isGroupAdminRole() }) {
                "Group welcome must contain at least one admin"
            }
            if (existingState == null) {
                val authority =
                    packet.members.singleOrNull { member ->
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
                    payload = payloadEncoder.encodeWelcome(packet),
                    signature = packet.ownerSignature,
                    signingPublicKey = expectedOwnerSigningPublicKey
                ).getOrThrow()

            val contested = existingState?.isContestedBy(packet, expectedOwnerSigningPublicKey) == true
            if (existingState != null && packet.epoch == existingState.currentEpoch && !contested) {
                check(
                    existingState.welcomePacketId == packet.packetId &&
                        existingState.localSigningPublicKey.contentEquals(localSigningPublicKey)
                ) {
                    "Group welcome conflicts with existing security state"
                }
            }

            check(
                packet.members.any { member ->
                    member.signingPublicKey.contentEquals(localSigningPublicKey) &&
                        member.encryptionPublicKey.contentEquals(localEncryptionKeyPair.publicKey)
                }
            ) {
                "Local identity is not a member of this group"
            }

            val groupKey =
                if (existingState == null || packet.epoch > existingState.currentEpoch || contested) {
                    groupCrypto
                        .unwrapGroupKey(
                            wrappedGroupKey = packet.wrappedGroupKey,
                            localEncryptionPublicKey = localEncryptionKeyPair.publicKey,
                            localEncryptionPrivateKey = localEncryptionKeyPair.privateKey
                        ).getOrThrow()
                } else {
                    groupKeyDataSource
                        .load(packet.groupId, packet.epoch)
                        ?: error("Existing group key was not found")
                }

            OpenedGroupWelcomeDto(
                packet = packet,
                groupKey = groupKey,
                replacesContestedEpoch = contested,
                dropsLocalChange = contested && existingState.epochSignerSigningPublicKey.contentEquals(localSigningPublicKey)
            )
        }

    /**
     * Another admin's version of the installed epoch. The losing version is refused, like any rejected packet,
     * so it is dropped instead of retried; the winning one replaces the installed epoch.
     */
    private fun GroupSecurityStateEntity.isContestedBy(packet: GroupCreatedPacket, signer: ByteArray): Boolean {
        val installedSigner = epochSignerSigningPublicKey ?: return false
        if (packet.epoch != currentEpoch || installedSigner.contentEquals(signer)) return false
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
            val packet = openedWelcome.packet
            val localMember =
                packet.members.single { member ->
                    member.signingPublicKey.contentEquals(localSigningPublicKey)
                }
            val authority =
                packet.members.firstOrNull { member ->
                    member.signingPublicKey.contentEquals(authoritySigningPublicKey)
                }
            val authorityLeft =
                authority == null &&
                    packet.membershipChange?.reason == GroupMemberRemovedPacket.REASON_MEMBER_LEFT &&
                    packet.membershipChange?.memberSigningPublicKey.contentEquals(authoritySigningPublicKey)
            check(authority?.role?.isGroupAdminRole() == true || authorityLeft) {
                "Group welcome authority is not an admin"
            }

            groupKeyDataSource
                .save(
                    groupId = packet.groupId,
                    epoch = packet.epoch,
                    groupKey = openedWelcome.groupKey
                )

            val existingState = groupSecurityStore.findState(packet.groupId)
            val joinedState =
                GroupSecurityStateEntity(
                    groupId = packet.groupId,
                    currentEpoch = packet.epoch,
                    welcomePacketId = packet.packetId,
                    ownerContactId = ownerContactId,
                    ownerSigningPublicKey = authority?.signingPublicKey?.copyOf() ?: authoritySigningPublicKey.copyOf(),
                    localSigningPublicKey = localSigningPublicKey.copyOf(),
                    localRole = localMember.role,
                    updatedAtEpochMilliseconds = receivedAtEpochMilliseconds,
                    epochSignerSigningPublicKey = authoritySigningPublicKey.copyOf()
                )
            if (openedWelcome.replacesContestedEpoch) {
                groupSecurityStore.replaceContestedEpoch(state = joinedState, memberKeys = memberKeys)
            } else if (existingState == null || packet.epoch > existingState.currentEpoch) {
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
            if (packet.epoch > INITIAL_EPOCH) {
                groupKeyDataSource
                    .deleteBefore(
                        groupId = packet.groupId,
                        epoch = packet.epoch - 1
                    )
            }
        }

    private companion object {
        const val INITIAL_EPOCH = 1
    }
}
