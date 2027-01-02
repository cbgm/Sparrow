package com.cbgm.sparrow.feature.membership.data.repository

import com.cbgm.sparrow.core.crypto.hash.CryptoHash
import com.cbgm.sparrow.core.crypto.key.LocalEncryptionKeyPair
import com.cbgm.sparrow.core.crypto.key.LocalSigningKeyPair
import com.cbgm.sparrow.core.packet.ProtocolVersion
import com.cbgm.sparrow.core.packet.profile.ProfilePictureMetadata
import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.data.database.entity.GroupMemberKeyEntity
import com.cbgm.sparrow.feature.membership.data.datasource.GroupKeyLocalDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupOwnerSecurityDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupSecurityStoreDataSource
import com.cbgm.sparrow.feature.membership.data.dto.GroupCiphertextDto
import com.cbgm.sparrow.feature.membership.data.engine.GroupCrypto
import com.cbgm.sparrow.feature.membership.data.engine.GroupWelcomeSecurity
import com.cbgm.sparrow.feature.membership.data.mapper.GroupKeyConfirmationMapper
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipPayloadMapper
import com.cbgm.sparrow.feature.membership.domain.model.EncryptedGroupMessage
import com.cbgm.sparrow.feature.membership.domain.model.GroupKeyMaterial
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcome
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcomeMemberKey
import com.cbgm.sparrow.feature.membership.domain.model.OpenedGroupWelcome
import com.cbgm.sparrow.feature.membership.domain.model.SecuredGroupMessage
import com.cbgm.sparrow.feature.membership.domain.repository.GroupSecurityRepository

internal class GroupSecurityRepositoryImpl internal constructor(
    private val groupCrypto: GroupCrypto,
    private val cryptoHash: CryptoHash,
    private val groupMembershipPayloadMapper: GroupMembershipPayloadMapper,
    private val groupSecurityStore: GroupSecurityStoreDataSource,
    private val groupKeyLocalDataSource: GroupKeyLocalDataSource,
    private val groupWelcomeSecurity: GroupWelcomeSecurity,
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
        message: EncryptedGroupMessage,
        senderContactId: String,
        currentEpoch: Int
    ): Boolean =
        message.epoch == currentEpoch - 1 &&
            groupSecurityStore.findMemberKey(message.groupId, currentEpoch, senderContactId) != null

    override fun createKeyConfirmation(
        groupId: String,
        epoch: Int,
        groupKey: ByteArray
    ): Result<ByteArray> =
        safeCall { GroupKeyConfirmationMapper.create(cryptoHash, groupId, epoch, groupKey) }

    override suspend fun openWelcome(
        welcome: GroupWelcome,
        senderContactId: String,
        expectedOwnerEncryptionPublicKey: ByteArray,
        expectedOwnerSigningPublicKey: ByteArray,
        localEncryptionKeyPair: LocalEncryptionKeyPair,
        localSigningPublicKey: ByteArray
    ): Result<OpenedGroupWelcome> =
        groupWelcomeSecurity.openWelcome(
            welcome = welcome,
            senderContactId = senderContactId,
            expectedOwnerEncryptionPublicKey = expectedOwnerEncryptionPublicKey,
            expectedOwnerSigningPublicKey = expectedOwnerSigningPublicKey,
            localEncryptionKeyPair = localEncryptionKeyPair,
            localSigningPublicKey = localSigningPublicKey
        )

    override suspend fun persistJoinedGroup(
        openedWelcome: OpenedGroupWelcome,
        ownerContactId: String,
        authoritySigningPublicKey: ByteArray,
        localSigningPublicKey: ByteArray,
        memberKeys: List<GroupWelcomeMemberKey>,
        receivedAtEpochMilliseconds: Long
    ): Result<Unit> =
        groupWelcomeSecurity.persistJoinedGroup(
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
    ): Result<SecuredGroupMessage> =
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
                groupMembershipPayloadMapper.encodeMessageAssociatedData(
                    version = ProtocolVersion.CURRENT,
                    groupId = groupId,
                    epoch = state.currentEpoch,
                    messageId = messageId,
                    sentAtEpochMilliseconds = sentAtEpochMilliseconds,
                    profilePicture = profilePicture
                )
            val encrypted =
                groupCrypto
                    .encryptMessage(
                        plaintext = plaintext.encodeToByteArray(),
                        associatedData = associatedData,
                        groupKey = groupKey
                    ).getOrThrow()
            val signaturePayload =
                groupMembershipPayloadMapper.encodeMessageSignature(
                    associatedData = associatedData,
                    nonce = encrypted.nonce,
                    ciphertext = encrypted.ciphertext
                )
            val signature =
                groupCrypto
                    .sign(
                        payload = signaturePayload,
                        signingPrivateKey = localSigningKeyPair.privateKey
                    ).getOrThrow()

            SecuredGroupMessage(
                epoch = state.currentEpoch,
                nonce = encrypted.nonce,
                ciphertext = encrypted.ciphertext,
                senderSignature = signature
            )
        }

    override suspend fun decryptMessage(
        message: EncryptedGroupMessage,
        senderContactId: String
    ): Result<String> =
        safeSuspendCall {
            val state =
                groupSecurityStore.findState(message.groupId)
                    ?: error("Group security state was not found")
            check(
                message.epoch == state.currentEpoch ||
                    isPreviousEpochOfCurrentMember(message, senderContactId, state.currentEpoch)
            ) {
                "Group message uses epoch ${message.epoch}, expected ${state.currentEpoch}"
            }
            val memberKey =
                groupSecurityStore.findMemberKey(
                    groupId = message.groupId,
                    epoch = message.epoch,
                    contactId = senderContactId
                ) ?: error("Sender is not a member of the current group epoch")
            val associatedData =
                groupMembershipPayloadMapper.encodeMessageAssociatedData(
                    version = message.version,
                    groupId = message.groupId,
                    epoch = message.epoch,
                    messageId = message.messageId,
                    sentAtEpochMilliseconds = message.sentAtEpochMilliseconds,
                    profilePicture = message.profilePicture
                )
            val signaturePayload =
                groupMembershipPayloadMapper.encodeMessageSignature(
                    associatedData = associatedData,
                    nonce = message.nonce,
                    ciphertext = message.ciphertext
                )

            groupCrypto
                .verify(
                    payload = signaturePayload,
                    signature = message.senderSignature,
                    signingPublicKey = memberKey.signingPublicKey
                ).getOrThrow()

            val groupKey =
                groupKeyLocalDataSource
                    .load(message.groupId, message.epoch)
                    ?: error("Group key was not found")
            val plaintext =
                groupCrypto
                    .decryptMessage(
                        ciphertext =
                            GroupCiphertextDto(
                                nonce = message.nonce,
                                ciphertext = message.ciphertext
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
