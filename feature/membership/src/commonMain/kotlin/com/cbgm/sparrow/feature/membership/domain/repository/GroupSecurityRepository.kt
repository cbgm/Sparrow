package com.cbgm.sparrow.feature.membership.domain.repository

import com.cbgm.sparrow.core.crypto.key.LocalEncryptionKeyPair
import com.cbgm.sparrow.core.crypto.key.LocalSigningKeyPair
import com.cbgm.sparrow.core.packet.GroupChatMessagePacket
import com.cbgm.sparrow.core.packet.profile.ProfilePictureMetadata
import com.cbgm.sparrow.feature.membership.domain.model.GroupKeyMaterial
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcome
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcomeMemberKey
import com.cbgm.sparrow.feature.membership.domain.model.OpenedGroupWelcomeDto
import com.cbgm.sparrow.feature.membership.domain.model.SecuredGroupMessageDto

/** Membership owns the secure group epoch/key lifecycle and message crypto. */
interface GroupSecurityRepository {
    /** Install the owner-only first epoch before any invitation is accepted. Idempotent. */
    suspend fun initializeOwnedGroup(
        groupId: String,
        createdAtEpochMilliseconds: Long,
        localSigningKeyPair: LocalSigningKeyPair
    ): Result<Unit>

    fun createKeyConfirmation(groupId: String, epoch: Int, groupKey: ByteArray): Result<ByteArray>

    suspend fun openWelcome(
        welcome: GroupWelcome,
        senderContactId: String,
        expectedOwnerEncryptionPublicKey: ByteArray,
        expectedOwnerSigningPublicKey: ByteArray,
        localEncryptionKeyPair: LocalEncryptionKeyPair,
        localSigningPublicKey: ByteArray
    ): Result<OpenedGroupWelcomeDto>

    suspend fun persistJoinedGroup(
        openedWelcome: OpenedGroupWelcomeDto,
        ownerContactId: String,
        authoritySigningPublicKey: ByteArray,
        localSigningPublicKey: ByteArray,
        memberKeys: List<GroupWelcomeMemberKey>,
        receivedAtEpochMilliseconds: Long
    ): Result<Unit>

    suspend fun encryptMessage(
        groupId: String,
        messageId: String,
        sentAtEpochMilliseconds: Long,
        plaintext: String,
        localSigningKeyPair: LocalSigningKeyPair,
        profilePicture: ProfilePictureMetadata = ProfilePictureMetadata()
    ): Result<SecuredGroupMessageDto>

    suspend fun decryptMessage(packet: GroupChatMessagePacket, senderContactId: String): Result<String>

    /** Every group key in the device key store, for a backup. */
    suspend fun exportGroupKeys(): Result<List<GroupKeyMaterial>>

    /** Stores the group keys of a backup in the device key store. */
    suspend fun restoreGroupKeys(keys: List<GroupKeyMaterial>): Result<Unit>

    /** Deletes every key of [groupId] from the device key store, after the local member left or deleted it. */
    suspend fun deleteGroupKeys(groupId: String): Result<Unit>
}
