package com.cbgm.sparrow.feature.applock.domain.usecase

import com.cbgm.sparrow.feature.applock.domain.repository.StoredFileRepository

/** Runs after the start: converts files of older versions; it waits for the unlock like the database. */
class EncryptStoredFilesUseCase(
    private val repository: StoredFileRepository
) {
    suspend operator fun invoke(): Result<Unit> = repository.encryptExistingFiles()
}
