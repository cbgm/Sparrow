package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.core.crypto.hash.CryptoHash
import com.cbgm.sparrow.core.crypto.key.LocalSigningKeyPair
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.data.database.entity.GroupMemberKeyEntity
import com.cbgm.sparrow.data.database.transaction.DatabaseTransactionRunner
import com.cbgm.sparrow.feature.membership.data.dto.CreatedGroupSecurityDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupWelcomeRecipientDto
import com.cbgm.sparrow.feature.membership.data.dto.isGroupAdminRole
import com.cbgm.sparrow.feature.membership.data.engine.GroupCrypto
import com.cbgm.sparrow.feature.membership.data.mapper.GroupKeyConfirmationMapper
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipPayloadMapper
import com.cbgm.sparrow.feature.membership.domain.model.GroupMember
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipChange
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcome

/**
 * Group epoch changes are Membership-owned. No Chats-implemented datasource or callback.
 *
 * A rotation commits the new epoch and saves its welcomes as pending group packets in one database transaction:
 * a crash or a failed save in between would otherwise leave members without the key, and the next rotation would
 * skip an epoch for them. The previous epoch's key stays, so messages sent just before the change can still be read.
 */
internal class GroupEpochSecurityDataSource(
    private val groupCrypto: GroupCrypto,
    private val cryptoHash: CryptoHash,
    private val groupMembershipPayloadMapper: GroupMembershipPayloadMapper,
    private val securityStore: GroupSecurityStoreDataSource,
    private val groupKeyLocalDataSource: GroupKeyLocalDataSource,
    private val pendingGroupPacketLocalDataSource: PendingGroupPacketLocalDataSource,
    private val transactions: DatabaseTransactionRunner
) {
    suspend fun verifyKeyConfirmation(groupId: String, epoch: Int, confirmation: ByteArray) {
        val key = groupKeyLocalDataSource.load(groupId, epoch)
            ?: error("Group key was not found")
        check(GroupKeyConfirmationMapper.create(cryptoHash, groupId, epoch, key).contentEquals(confirmation)) {
            "Group key confirmation does not match"
        }
    }

    suspend fun rotateOwnedGroup(
        groupId: String,
        title: String,
        createdAtEpochMilliseconds: Long,
        updatedAtEpochMilliseconds: Long,
        groupMembers: List<GroupMember>,
        memberKeys: List<GroupMemberKeyEntity>,
        recipients: List<GroupWelcomeRecipientDto>,
        localSigningKeyPair: LocalSigningKeyPair,
        membershipChange: GroupMembershipChange? = null
    ): Result<CreatedGroupSecurityDto> =
        safeSuspendCall {
            val existingState =
                securityStore.findState(groupId)
                    ?: error("Group security state was not found")
            check(existingState.localRole.isGroupAdminRole()) {
                "Only a group admin may rotate the group epoch"
            }
            check(existingState.localSigningPublicKey.contentEquals(localSigningKeyPair.publicKey)) {
                "Local admin signing key does not match the current security state"
            }

            val nextEpoch = existingState.currentEpoch + 1
            check(memberKeys.all { memberKey -> memberKey.epoch == nextEpoch }) {
                "Every member key must belong to the next group epoch"
            }
            val groupKey = groupCrypto.generateGroupKey().getOrThrow()
            groupKeyLocalDataSource
                .save(
                    groupId = groupId,
                    epoch = nextEpoch,
                    groupKey = groupKey
                )

            val nextState =
                existingState.copy(
                    currentEpoch = nextEpoch,
                    welcomePacketId = null,
                    updatedAtEpochMilliseconds = updatedAtEpochMilliseconds,
                    epochSignerSigningPublicKey = localSigningKeyPair.publicKey.copyOf()
                )

            val welcomes =
                recipients.associate { recipient ->
                    val wrappedGroupKey =
                        groupCrypto
                            .wrapGroupKey(
                                groupKey = groupKey,
                                recipientEncryptionPublicKey = recipient.encryptionPublicKey
                            ).getOrThrow()
                    val unsignedWelcome =
                        GroupWelcome(
                            packetId = "group-welcome-$groupId-${recipient.invitationId}-$nextEpoch",
                            groupId = groupId,
                            title = title,
                            createdAtEpochMilliseconds = createdAtEpochMilliseconds,
                            epoch = nextEpoch,
                            members = groupMembers,
                            wrappedGroupKey = wrappedGroupKey,
                            ownerSignature = UNSIGNED_PACKET_MARKER,
                            membershipChange = membershipChange
                        )
                    val signature =
                        groupCrypto
                            .sign(
                                payload = groupMembershipPayloadMapper.encodeWelcome(unsignedWelcome),
                                signingPrivateKey = localSigningKeyPair.privateKey
                            ).getOrThrow()

                    recipient.contactId to unsignedWelcome.copy(ownerSignature = signature)
                }

            transactions.inTransaction {
                securityStore.replaceCurrentEpoch(
                    state = nextState,
                    memberKeys = memberKeys
                )
                pendingGroupPacketLocalDataSource.saveMessages(welcomes).getOrThrow()
            }

            groupKeyLocalDataSource
                .deleteBefore(
                    groupId = groupId,
                    epoch = nextEpoch - 1
                )

            CreatedGroupSecurityDto(welcomesByContactId = welcomes)
        }

    private companion object {
        val UNSIGNED_PACKET_MARKER = byteArrayOf(0)
    }
}
