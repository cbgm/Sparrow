package com.cbgm.sparrow.feature.backup.domain.usecase

import com.cbgm.sparrow.core.crypto.backup.BackupArchiveCipher
import com.cbgm.sparrow.feature.backup.domain.model.BackupContent
import com.cbgm.sparrow.feature.backup.domain.repository.BackupRepository
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalEncryptionKeyPairUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalSigningKeyPairUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ExportGroupKeysUseCase

class CreateBackupUseCase(
    private val repository: BackupRepository,
    private val getLocalEncryptionKeyPair: GetLocalEncryptionKeyPairUseCase,
    private val getLocalSigningKeyPair: GetLocalSigningKeyPairUseCase,
    private val exportGroupKeys: ExportGroupKeysUseCase
) {
    /** Attachments only make sense together with the messages they belong to. */
    suspend operator fun invoke(content: BackupContent, password: CharArray, destination: String): Result<Unit> {
        if (password.size < BackupArchiveCipher.MIN_PASSWORD_LENGTH) {
            return Result.failure(IllegalArgumentException("The backup password is too short"))
        }
        val encryptionKeyPair = getLocalEncryptionKeyPair().getOrElse { error -> return Result.failure(error) }
        val signingKeyPair = getLocalSigningKeyPair().getOrElse { error -> return Result.failure(error) }
        val groupKeys = exportGroupKeys().getOrElse { error -> return Result.failure(error) }
        return repository.create(
            content = content.copy(includeAttachments = content.includeAttachments && content.includeMessages),
            password = password,
            destination = destination,
            encryptionKeyPair = encryptionKeyPair,
            signingKeyPair = signingKeyPair,
            groupKeys = groupKeys
        )
    }
}
