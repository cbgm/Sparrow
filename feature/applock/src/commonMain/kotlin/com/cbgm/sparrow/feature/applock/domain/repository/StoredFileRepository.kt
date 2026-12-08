package com.cbgm.sparrow.feature.applock.domain.repository

interface StoredFileRepository {
    /** Encrypts private files still stored in plain form by an older version. */
    suspend fun encryptExistingFiles(): Result<Unit>
}
