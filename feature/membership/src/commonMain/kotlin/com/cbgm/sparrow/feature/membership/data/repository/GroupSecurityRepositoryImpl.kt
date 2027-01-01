package com.cbgm.sparrow.feature.membership.data.repository

import com.cbgm.sparrow.core.crypto.hash.CryptoHash
import com.cbgm.sparrow.core.crypto.key.LocalEncryptionKeyPair
import com.cbgm.sparrow.core.crypto.key.LocalSigningKeyPair
import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.data.database.entity.GroupMemberKeyEntity
import com.cbgm.sparrow.feature.membership.data.datasource.GroupCryptoDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupKeyLocalDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupOwnerSecurityDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupSecurityStoreDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupWelcomeSecurityDataSource
import com.cbgm.sparrow.feature.membership.data.dto.GroupCiphertextDto
import com.cbgm.sparrow.feature.membership.data.mapper.GroupKeyConfirmationMapper
import com.cbgm.sparrow.feature.membership.domain.model.GroupKeyMaterial
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcomeMemberKey
import com.cbgm.sparrow.feature.membership.domain.model.OpenedGroupWelcomeDto
import com.cbgm.sparrow.feature.membership.domain.model.SecuredGroupMessageDto
import com.cbgm.sparrow.feature.membership.domain.repository.GroupSecurityRepository
import com.cbgm.sparrow.protocol.packet.GroupChatMessagePacket
import com.cbgm.sparrow.protocol.packet.GroupCreatedPacket
import com.cbgm.sparrow.protocol.packet.GroupProtocolPayloadEncoder
import com.cbgm.sparrow.protocol.profile.ProfilePictureMetadata
import com.cbgm.sparrow.protocol.version.ProtocolVersion

internal class GroupSecurityRepositoryImpl internal constructor(
    private val groupCryptoDataSource: GroupCryptoDataSource,
    private val cryptoHash: CryptoHash,
    private val payloadEncoder: GroupProtocolPayloadEncoder,
    private val groupSecurityStore: GroupSecurityStoreDataSource,
    private val groupKeyLocalDataSource: GroupKeyLocalDataSource,
    private val groupWelcomeSecurityDataSource: GroupWelcomeSecurityDataSource,
    private val ownerSecurity: GroupOwnerSecurityDataSource
) : GroupSecurityRepository {
    override suspend fun initializeOwnedGroup(
        groupId: String,
        createdAtEpochMilliseconds: Long,
        localSigningKeyPair: LocalSigningKeyPair
    ): Result<Unit> = ownerSecurity.initializeOwnedGroup(groupId, createdAtEpochMilliseconds, localSigningKeyPair)

    /**
     * A message sent just before a membership change still uses the previous epoch. It is read with that epoch's
     * key, but only from a sender who is still a member, so a removed member cannot use the old key.
     */
    private suspend fun isPreviousEpochOfCurrentMember(
        packet: GroupChatMessagePacket,
        senderContactId: String,
        currentEpoch: Int
    ): Boolean =
        packet.epoch == currentEpoch - 1 &&
            groupSecurityStore.findMemberKey(packet.groupId, currentEpoch, senderContactId) != null

    override fun createKeyConfirmation(
        groupId: String,
        epoch: Int,
        groupKey: ByteArray
    ): Result<ByteArray> =
        safeCall { GroupKeyConfirmationMapper.create(cryptoHash, groupId, epoch, groupKey) }

    override suspend fun openWelcome(
        packet: GroupCreatedPacket,
        senderContactId: String,
        expectedOwnerEncryptionPublicKey: ByteArray,
        expectedOwnerSigningPublicKey: ByteArray,
        localEncryptionKeyPair: LocalEncryptionKeyPair,
        localSigningPublicKey: ByteArray
    ): Result<OpenedGroupWelcomeDto> =
        groupWelcomeSecurityDataSource.openWelcome(
            packet = packet,
            senderContactId = senderContactId,
            expectedOwnerEncryptionPublicKey = expectedOwnerEncryptionPublicKey,
            expectedOwnerSigningPublicKey = expectedOwnerSigningPublicKey,
            localEncryptionKeyPair = localEncryptionKeyPair,
            localSigningPublicKey = localSigningPublicKey
        )

    override suspend fun persistJoinedGroup(
        openedWelcome: OpenedGroupWelcomeDto,
        ownerContactId: String,
        authoritySigningPublicKey: ByteArray,
        localSigningPublicKey: ByteArray,
        memberKeys: List<GroupWelcomeMemberKey>,
        receivedAtEpochMilliseconds: Long
    ): Result<Unit> =
        groupWelcomeSecurityDataSource.persistJoinedGroup(
            openedWelcome = openedWelcome,
            ownerContactId = ownerContactId,
            authoritySigningPublicKey = authoritySigningPublicKey,
            localSigningPublicKey = localSigningPublicKey,
            memberKeys = memberKeys.map { key ->
                GroupMemberKeyEntity(
                    groupId = key.groupId,
                    epoch = key.epoch,
                    contactId = key.contactId,
                    encryptionPublicKey = key.encryptionPublicKey,
                    signingPublicKey = key.signingPublicKey,
                    role = key.role,
                    phoneNumber = key.phoneNumber
                )
            },
            receivedAtEpochMilliseconds = receivedAtEpochMilliseconds
        )

    override suspend fun encryptMessage(
        groupId: String,
        messageId: String,
        sentAtEpochMilliseconds: Long,
        plaintext: String,
        localSigningKeyPair: LocalSigningKeyPair,
        profilePicture: ProfilePictureMetadata
    ): Result<SecuredGroupMessageDto> =
        safeSuspendCall {
            val state = groupSecurityStore.findState(groupId) ?: error("Group security state was not found")
            check(state.localSigningPublicKey.contentEquals(localSigningKeyPair.publicKey)) {
                "Local signing identity is not a member of the current group epoch"
            }
            val groupKey =
                groupKeyLocalDataSource
                    .load(groupId, state.currentEpoch)
                    ?: error("Group key was not found")
            val associatedData =
                payloadEncoder.encodeMessageAssociatedData(
                    version = ProtocolVersion.CURRENT,
                    groupId = groupId,
                    epoch = state.currentEpoch,
                    messageId = messageId,
                    sentAtEpochMilliseconds = sentAtEpochMilliseconds,
                    profilePicture = profilePicture
                )
            val encrypted =
                groupCryptoDataSource
                    .encryptMessage(
                        plaintext = plaintext.encodeToByteArray(),
                        associatedData = associatedData,
                        groupKey = groupKey
                    ).getOrThrow()
            val signaturePayload =
                payloadEncoder.encodeMessageSignature(
                    associatedData = associatedData,
                    nonce = encrypted.nonce,
                    ciphertext = encrypted.ciphertext
                )
            val signature =
                groupCryptoDataSource
                    .sign(
                        payload = signaturePayload,
                        signingPrivateKey = localSigningKeyPair.privateKey
                    ).getOrThrow()

            SecuredGroupMessageDto(
                epoch = state.currentEpoch,
                nonce = encrypted.nonce,
                ciphertext = encrypted.ciphertext,
                senderSignature = signature
            )
        }

    override suspend fun decryptMessage(
        packet: GroupChatMessagePacket,
        senderContactId: String
    ): Result<String> =
        safeSuspendCall {
            val state =
                groupSecurityStore.findState(packet.groupId)
                    ?: error("Group security state was not found")
            check(
                packet.epoch == state.currentEpoch ||
                    isPreviousEpochOfCurrentMember(packet, senderContactId, state.currentEpoch)
            ) {
                "Group message uses epoch ${packet.epoch}, expected ${state.currentEpoch}"
            }
            val memberKey =
                groupSecurityStore.findMemberKey(
                    groupId = packet.groupId,
                    epoch = packet.epoch,
                    contactId = senderContactId
                ) ?: error("Sender is not a member of the current group epoch")
            val associatedData =
                payloadEncoder.encodeMessageAssociatedData(
                    version = packet.version,
                    groupId = packet.groupId,
                    epoch = packet.epoch,
                    messageId = packet.messageId,
                    sentAtEpochMilliseconds = packet.sentAtEpochMilliseconds,
                    profilePicture = packet.profilePicture
                )
            val signaturePayload =
                payloadEncoder.encodeMessageSignature(
                    associatedData = associatedData,
                    nonce = packet.nonce,
                    ciphertext = packet.ciphertext
                )

            groupCryptoDataSource
                .verify(
                    payload = signaturePayload,
                    signature = packet.senderSignature,
                    signingPublicKey = memberKey.signingPublicKey
                ).getOrThrow()

            val groupKey =
                groupKeyLocalDataSource
                    .load(packet.groupId, packet.epoch)
                    ?: error("Group key was not found")
            val plaintext =
                groupCryptoDataSource
                    .decryptMessage(
                        ciphertext =
                            GroupCiphertextDto(
                                nonce = packet.nonce,
                                ciphertext = packet.ciphertext
                            ),
                        associatedData = associatedData,
                        groupKey = groupKey
                    ).getOrThrow()
                    .decodeToString(throwOnInvalidSequence = true)

            require(plaintext.isNotBlank()) { "Decrypted group message must not be blank" }
            plaintext
        }

    override suspend fun exportGroupKeys(): Result<List<GroupKeyMaterial>> =
        safeSuspendCall { groupKeyLocalDataSource.all() }

    override suspend fun restoreGroupKeys(keys: List<GroupKeyMaterial>): Result<Unit> =
        safeSuspendCall {
            keys.forEach { key -> groupKeyLocalDataSource.save(groupId = key.groupId, epoch = key.epoch, groupKey = key.key) }
        }

    override suspend fun deleteGroupKeys(groupId: String): Result<Unit> = safeSuspendCall { groupKeyLocalDataSource.deleteGroup(groupId) }
}
