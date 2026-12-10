package com.cbgm.sparrow.feature.backup.domain.usecase

import com.cbgm.sparrow.core.crypto.backup.BackupArchiveCipher
import com.cbgm.sparrow.feature.backup.domain.model.BackupContent
import com.cbgm.sparrow.feature.backup.domain.repository.BackupRepository

class CreateBackupUseCase(
    private val repository: BackupRepository
) {
    /** Attachments only make sense together with the messages they belong to. */
    suspend operator fun invoke(content: BackupContent, password: CharArray, destination: String): Result<Unit> {
        if (password.size < BackupArchiveCipher.MIN_PASSWORD_LENGTH) {
            return Result.failure(IllegalArgumentException("The backup password is too short"))
        }
        return repository.create(
            content = content.copy(includeAttachments = content.includeAttachments && content.includeMessages),
            password = password,
            destination = destination
        )
    }
}
