package com.cbgm.sparrow.core.packet.invitation

import com.cbgm.sparrow.core.packet.profile.ProfilePictureMetadata
import com.cbgm.sparrow.core.util.bytes.ByteArrays

class ContactInvitationPayloadEncoder {
    fun encodeInvite(
        packetId: String,
        version: Int,
        invitationId: String,
        displayName: String?,
        createdAtEpochMilliseconds: Long,
        expiresAtEpochMilliseconds: Long,
        profilePicture: ProfilePictureMetadata,
        inviteChallenge: ByteArray,
        encryptionPublicKey: ByteArray,
        signingPublicKey: ByteArray,
        autoSharesIdentity: Boolean = false
    ): ByteArray =
        withAuthenticatedSharingFlag(
            autoSharesIdentity,
            encode(
                domainSeparator = "Sparrow.ContactInvite",
                packetId.encodeToByteArray(),
                ByteArrays.encodeInt(version),
                invitationId.encodeToByteArray(),
                encodeNullableString(displayName),
                ByteArrays.encodeLong(createdAtEpochMilliseconds),
                ByteArrays.encodeLong(expiresAtEpochMilliseconds),
                encodeProfilePicture(profilePicture),
                inviteChallenge,
                encryptionPublicKey,
                signingPublicKey
            )
        )

    fun encodeAccepted(
        packetId: String,
        version: Int,
        invitationId: String,
        acceptedAtEpochMilliseconds: Long,
        profilePicture: ProfilePictureMetadata,
        inviteChallenge: ByteArray,
        responseChallenge: ByteArray,
        inviterEncryptionPublicKey: ByteArray,
        inviterSigningPublicKey: ByteArray,
        responderEncryptionPublicKey: ByteArray,
        responderSigningPublicKey: ByteArray,
        autoSharesIdentity: Boolean = false
    ): ByteArray =
        withAuthenticatedSharingFlag(
            autoSharesIdentity,
            encode(
                domainSeparator = "Sparrow.ContactInviteAccepted",
                packetId.encodeToByteArray(),
                ByteArrays.encodeInt(version),
                invitationId.encodeToByteArray(),
                ByteArrays.encodeLong(acceptedAtEpochMilliseconds),
                encodeProfilePicture(profilePicture),
                inviteChallenge,
                responseChallenge,
                inviterEncryptionPublicKey,
                inviterSigningPublicKey,
                responderEncryptionPublicKey,
                responderSigningPublicKey
            )
        )

    fun encodeReady(
        packetId: String,
        version: Int,
        invitationId: String,
        readyAtEpochMilliseconds: Long,
        profilePicture: ProfilePictureMetadata,
        responseChallenge: ByteArray,
        acceptedResponderEncryptionPublicKey: ByteArray,
        acceptedResponderSigningPublicKey: ByteArray,
        senderEncryptionPublicKey: ByteArray,
        senderSigningPublicKey: ByteArray
    ): ByteArray =
        encode(
            domainSeparator = "Sparrow.ContactReady",
            packetId.encodeToByteArray(),
            ByteArrays.encodeInt(version),
            invitationId.encodeToByteArray(),
            ByteArrays.encodeLong(readyAtEpochMilliseconds),
            encodeProfilePicture(profilePicture),
            responseChallenge,
            acceptedResponderEncryptionPublicKey,
            acceptedResponderSigningPublicKey,
            senderEncryptionPublicKey,
            senderSigningPublicKey
        )

    fun encodeDeclined(
        packetId: String,
        version: Int,
        invitationId: String,
        declinedAtEpochMilliseconds: Long,
        inviteChallenge: ByteArray,
        declinerSigningPublicKey: ByteArray
    ): ByteArray =
        encode(
            domainSeparator = "Sparrow.ContactInviteDeclined",
            packetId.encodeToByteArray(),
            ByteArrays.encodeInt(version),
            invitationId.encodeToByteArray(),
            ByteArrays.encodeLong(declinedAtEpochMilliseconds),
            inviteChallenge,
            declinerSigningPublicKey
        )

    /** Preserve legacy manual signatures; a true flag adds an authenticated field.
     *  Removing or changing the true flag invalidates the signature.
     */
    private fun withAuthenticatedSharingFlag(autoSharesIdentity: Boolean, payload: ByteArray): ByteArray =
        if (autoSharesIdentity) {
            ByteArrays.concatenate(payload, ByteArrays.withLengthPrefix(byteArrayOf(1)))
        } else {
            payload
        }

    private fun encode(
        domainSeparator: String,
        vararg fields: ByteArray
    ): ByteArray =
        ByteArrays.concatenate(
            ByteArrays.withLengthPrefix(domainSeparator.encodeToByteArray()),
            *fields.map { field -> ByteArrays.withLengthPrefix(field) }.toTypedArray()
        )

    private fun encodeProfilePicture(metadata: ProfilePictureMetadata): ByteArray =
        ByteArrays.concatenate(
            ByteArrays.encodeLong(metadata.changedAtEpochMilliseconds),
            byteArrayOf(if (metadata.hasPicture) 1 else 0),
            ByteArrays.withLengthPrefix(metadata.payload?.bytes ?: byteArrayOf())
        )

    private fun encodeNullableString(value: String?): ByteArray =
        if (value == null) {
            byteArrayOf(0)
        } else {
            ByteArrays.concatenate(byteArrayOf(1), value.encodeToByteArray())
        }
}
