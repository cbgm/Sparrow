package com.cbgm.sparrow.feature.backup.domain.usecase

import com.cbgm.sparrow.core.crypto.backup.BackupArchiveCipher
import com.cbgm.sparrow.feature.backup.domain.model.BackupContent
import com.cbgm.sparrow.feature.backup.domain.model.BackupOwner
import com.cbgm.sparrow.feature.backup.domain.repository.BackupRepository
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalEncryptionKeyPairUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalIdentityNameUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalPhoneNumberUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalSigningKeyPairUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ExportGroupKeysUseCase

class CreateBackupUseCase(
    private val repository: BackupRepository,
    private val getLocalEncryptionKeyPair: GetLocalEncryptionKeyPairUseCase,
    private val getLocalSigningKeyPair: GetLocalSigningKeyPairUseCase,
    private val exportGroupKeys: ExportGroupKeysUseCase,
    private val getLocalPhoneNumber: GetLocalPhoneNumberUseCase,
    private val getLocalIdentityName: GetLocalIdentityNameUseCase
) {
    /** Attachments only make sense together with the messages they belong to. */
    suspend operator fun invoke(content: BackupContent, password: CharArray, destination: String): Result<Unit> {
        if (password.size < BackupArchiveCipher.MIN_PASSWORD_LENGTH) {
            return Result.failure(IllegalArgumentException("The backup password is too short"))
        }
        val encryptionKeyPair = getLocalEncryptionKeyPair().getOrElse { error -> return Result.failure(error) }
        val signingKeyPair = getLocalSigningKeyPair().getOrElse { error -> return Result.failure(error) }
        val groupKeys = exportGroupKeys().getOrElse { error -> return Result.failure(error) }
        // Restoring then needs neither typed again.
        val owner = getLocalPhoneNumber().getOrNull()?.takeIf(String::isNotBlank)?.let { phoneNumber ->
            BackupOwner(phoneNumber = phoneNumber, name = getLocalIdentityName().getOrNull().orEmpty())
        }
        return repository.create(
            content = content.copy(includeAttachments = content.includeAttachments && content.includeMessages),
            owner = owner,
            password = password,
            destination = destination,
            encryptionKeyPair = encryptionKeyPair,
            signingKeyPair = signingKeyPair,
            groupKeys = groupKeys
        )
    }
}
