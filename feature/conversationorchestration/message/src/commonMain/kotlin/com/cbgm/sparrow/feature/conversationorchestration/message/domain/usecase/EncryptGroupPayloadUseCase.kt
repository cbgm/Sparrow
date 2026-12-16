package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalSigningKeyPairUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetMessageProfilePictureMetadataUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.SecureGroupMessageUseCase
import com.cbgm.sparrow.protocol.packet.GroupChatMessagePacket
import com.cbgm.sparrow.protocol.profile.ProfilePictureMetadata

/**
 * Encrypts one group plaintext once with the current epoch and addresses a copy to every recipient.
 * Message and operation packets differ only in their IDs, which the caller provides.
 */
class EncryptGroupPayloadUseCase(
    private val secureGroupMessage: SecureGroupMessageUseCase,
    private val getLocalSigningKeyPair: GetLocalSigningKeyPairUseCase,
    private val getMessageProfilePictureMetadata: GetMessageProfilePictureMetadataUseCase
) {
    suspend operator fun invoke(
        groupId: String,
        messageId: String,
        sentAtEpochMilliseconds: Long,
        plaintext: String,
        recipients: List<String>,
        packetIdFor: (contactId: String) -> String
    ): Result<Map<String, GroupChatMessagePacket>> =
        safeSuspendCall(logFailure = false) {
            val localSigningKeyPair = getLocalSigningKeyPair().getOrThrow()
            val profilePicture = getMessageProfilePictureMetadata().getOrElse { ProfilePictureMetadata() }
            val secured =
                secureGroupMessage(
                    groupId = groupId,
                    messageId = messageId,
                    sentAtEpochMilliseconds = sentAtEpochMilliseconds,
                    plaintext = plaintext,
                    localSigningKeyPair = localSigningKeyPair,
                    profilePicture = profilePicture
                ).getOrThrow()

            recipients.associateWith { contactId ->
                GroupChatMessagePacket(
                    packetId = packetIdFor(contactId),
                    groupId = groupId,
                    epoch = secured.epoch,
                    messageId = messageId,
                    sentAtEpochMilliseconds = sentAtEpochMilliseconds,
                    profilePicture = profilePicture,
                    nonce = secured.nonce.copyOf(),
                    ciphertext = secured.ciphertext.copyOf(),
                    senderSignature = secured.senderSignature.copyOf()
                )
            }
        }
}
