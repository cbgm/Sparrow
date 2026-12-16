package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.data.database.entity.GroupMemberKeyEntity
import com.cbgm.sparrow.data.database.entity.GroupSecurityStateEntity
import com.cbgm.sparrow.feature.membership.crypto.GroupCrypto
import com.cbgm.sparrow.feature.membership.crypto.GroupKeyStore
import com.cbgm.sparrow.feature.membership.data.model.CreatedGroupSecurityDto
import com.cbgm.sparrow.feature.membership.data.model.GROUP_OWNER_ROLE
import com.cbgm.sparrow.feature.membership.data.model.GroupWelcomeRecipientDto
import com.cbgm.sparrow.feature.membership.data.model.isGroupAdminRole
import com.cbgm.sparrow.protocol.identity.LocalSigningKeyPair
import com.cbgm.sparrow.protocol.packet.GroupCreatedPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberPayload
import com.cbgm.sparrow.protocol.packet.GroupProtocolPayloadEncoder

/** The first epoch of a group this device owns: its key, its security state and the first welcomes. */
internal class GroupOwnerSecurityDataSource(
    private val groupCrypto: GroupCrypto,
    private val payloadEncoder: GroupProtocolPayloadEncoder,
    private val securityStore: GroupSecurityStoreDataSource,
    private val groupKeyStore: GroupKeyStore
) {
    suspend fun initializeOwnedGroup(
        groupId: String,
        createdAtEpochMilliseconds: Long,
        localSigningKeyPair: LocalSigningKeyPair
    ): Result<Unit> =
        safeSuspendCall {
            require(groupId.isNotBlank()) { "Group ID must not be blank" }
            val state = securityStore.findState(groupId)
            if (state != null) {
                check(
                    state.localRole.isGroupAdminRole() &&
                        state.localSigningPublicKey.contentEquals(localSigningKeyPair.publicKey) &&
                        groupKeyStore.load(groupId, state.currentEpoch) != null
                ) { "Existing group security state is not a usable local owner epoch" }
                return@safeSuspendCall
            }
            // No remote member is admitted at creation; an empty recipient set creates
            // the persisted owner epoch/key without transmitting a welcome to invitees.
            createOwnedGroup(
                groupId = groupId,
                title = "",
                createdAtEpochMilliseconds = createdAtEpochMilliseconds,
                memberPayloads = emptyList(),
                memberKeys = emptyList(),
                recipients = emptyList(),
                localSigningKeyPair = localSigningKeyPair
            ).getOrThrow()
        }.map { }

    suspend fun createOwnedGroup(
        groupId: String,
        title: String,
        createdAtEpochMilliseconds: Long,
        memberPayloads: List<GroupMemberPayload>,
        memberKeys: List<GroupMemberKeyEntity>,
        recipients: List<GroupWelcomeRecipientDto>,
        localSigningKeyPair: LocalSigningKeyPair
    ): Result<CreatedGroupSecurityDto> =
        safeSuspendCall {
            val existingState = securityStore.findState(groupId)
            val state =
                if (existingState == null) {
                    GroupSecurityStateEntity(
                        groupId = groupId,
                        currentEpoch = INITIAL_EPOCH,
                        welcomePacketId = null,
                        ownerContactId = null,
                        ownerSigningPublicKey = localSigningKeyPair.publicKey.copyOf(),
                        localSigningPublicKey = localSigningKeyPair.publicKey.copyOf(),
                        localRole = GROUP_OWNER_ROLE,
                        updatedAtEpochMilliseconds = createdAtEpochMilliseconds,
                        epochSignerSigningPublicKey = localSigningKeyPair.publicKey.copyOf()
                    )
                } else {
                    check(
                        existingState.currentEpoch == INITIAL_EPOCH &&
                            existingState.welcomePacketId == null &&
                            existingState.localRole.isGroupAdminRole() &&
                            existingState.ownerSigningPublicKey.contentEquals(localSigningKeyPair.publicKey) &&
                            existingState.localSigningPublicKey.contentEquals(localSigningKeyPair.publicKey)
                    ) {
                        "Existing group security state does not belong to this owner activation"
                    }
                    existingState
                }
            val groupKey =
                if (existingState == null) {
                    groupCrypto.generateGroupKey().getOrThrow().also { generatedKey ->
                        groupKeyStore
                            .save(
                                groupId = groupId,
                                epoch = INITIAL_EPOCH,
                                groupKey = generatedKey
                            )
                    }
                } else {
                    groupKeyStore
                        .load(groupId, INITIAL_EPOCH)
                        ?: error("Existing owner group key was not found")
                }

            if (existingState == null) {
                securityStore.replaceCurrentEpoch(state = state, memberKeys = memberKeys)
            } else {
                securityStore.upsertMemberKeys(memberKeys)
            }

            val packets =
                recipients.associate { recipient ->
                    val wrappedGroupKey =
                        groupCrypto
                            .wrapGroupKey(
                                groupKey = groupKey,
                                recipientEncryptionPublicKey = recipient.encryptionPublicKey
                            ).getOrThrow()
                    val unsignedPacket =
                        GroupCreatedPacket(
                            packetId = "group-welcome-$groupId-${recipient.invitationId}-$INITIAL_EPOCH",
                            groupId = groupId,
                            title = title,
                            createdAtEpochMilliseconds = createdAtEpochMilliseconds,
                            epoch = INITIAL_EPOCH,
                            members = memberPayloads,
                            wrappedGroupKey = wrappedGroupKey,
                            ownerSignature = UNSIGNED_PACKET_MARKER
                        )
                    val signature =
                        groupCrypto
                            .sign(
                                payload = payloadEncoder.encodeWelcome(unsignedPacket),
                                signingPrivateKey = localSigningKeyPair.privateKey
                            ).getOrThrow()

                    recipient.contactId to unsignedPacket.copy(ownerSignature = signature)
                }

            CreatedGroupSecurityDto(welcomePacketsByContactId = packets)
        }

    private companion object {
        const val INITIAL_EPOCH = 1
        val UNSIGNED_PACKET_MARKER = byteArrayOf(0)
    }
}
