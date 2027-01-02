package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.core.crypto.key.LocalSigningKeyPair
import com.cbgm.sparrow.core.packet.profile.ProfilePictureMetadata
import com.cbgm.sparrow.feature.membership.domain.model.SecuredGroupMessageDto
import com.cbgm.sparrow.feature.membership.domain.repository.GroupSecurityRepository

class SecureGroupMessageUseCase(
    private val repository: GroupSecurityRepository
) {
    suspend operator fun invoke(
        groupId: String,
        messageId: String,
        sentAtEpochMilliseconds: Long,
        plaintext: String,
        localSigningKeyPair: LocalSigningKeyPair,
        profilePicture: ProfilePictureMetadata = ProfilePictureMetadata()
    ): Result<SecuredGroupMessageDto> =
        repository.encryptMessage(
            groupId = groupId,
            messageId = messageId,
            sentAtEpochMilliseconds = sentAtEpochMilliseconds,
            plaintext = plaintext,
            localSigningKeyPair = localSigningKeyPair,
            profilePicture = profilePicture
        )
}
