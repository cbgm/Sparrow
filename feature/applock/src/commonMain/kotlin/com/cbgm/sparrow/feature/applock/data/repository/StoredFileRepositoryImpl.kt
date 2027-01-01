package com.cbgm.sparrow.feature.applock.data.repository

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.data.database.security.StoredFileEncryption
import com.cbgm.sparrow.feature.applock.domain.repository.StoredFileRepository

internal class StoredFileRepositoryImpl(
    private val encryption: StoredFileEncryption
) : StoredFileRepository {
    private val logger = SparrowLog.withTag("StoredFiles")

    override suspend fun encryptExistingFiles(): Result<Unit> =
        safeSuspendCall { encryption.encryptExistingFiles() }
            .onFailure { error -> logger.error(error) { "Could not encrypt the stored files" } }
}
