package com.cbgm.sparrow.core.packet

import com.cbgm.sparrow.core.packet.profile.ProfilePictureMetadata
import com.cbgm.sparrow.core.packet.profile.ProfilePicturePayload
import kotlin.test.Test
import kotlin.test.assertFalse

class GroupProtocolPayloadEncoderTest {
    private val encoder = GroupProtocolPayloadEncoder()

    @Test
    fun messageEncodingBindsEpochTimestampNonceAndCiphertext() {
        val associatedData =
            encoder.encodeMessageAssociatedData(
                version = 1,
                groupId = "group-1",
                epoch = 2,
                messageId = "message-1",
                sentAtEpochMilliseconds = 123L
            )
        val signature =
            encoder.encodeMessageSignature(
                associatedData = associatedData,
                nonce = byteArrayOf(1, 2),
                ciphertext = byteArrayOf(3, 4)
            )
        val changedEpoch =
            encoder.encodeMessageAssociatedData(
                version = 1,
                groupId = "group-1",
                epoch = 3,
                messageId = "message-1",
                sentAtEpochMilliseconds = 123L
            )
        val changedProfile =
            encoder.encodeMessageAssociatedData(
                version = 1,
                groupId = "group-1",
                epoch = 2,
                messageId = "message-1",
                sentAtEpochMilliseconds = 123L,
                profilePicture =
                    ProfilePictureMetadata(
                        changedAtEpochMilliseconds = 10L,
                        hasPicture = true,
                        payload = ProfilePicturePayload(byteArrayOf(7))
                    )
            )
        val changedCiphertext =
            encoder.encodeMessageSignature(
                associatedData = associatedData,
                nonce = byteArrayOf(1, 2),
                ciphertext = byteArrayOf(3, 5)
            )

        assertFalse(associatedData.contentEquals(changedEpoch))
        assertFalse(associatedData.contentEquals(changedProfile))
        assertFalse(signature.contentEquals(changedCiphertext))
    }
}
