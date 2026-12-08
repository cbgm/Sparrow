package com.cbgm.sparrow.feature.media.domain.repository

import com.cbgm.sparrow.feature.media.domain.model.StoredMediaSelectionPaths

/** Selected, unsent attachments are kept in private app storage; not in UI state. */
interface MediaSelectionFileRepository {
    suspend fun save(
        id: String,
        bytes: ByteArray,
        previewBytes: ByteArray?
    ): Result<StoredMediaSelectionPaths>

    suspend fun read(localFilePath: String): Result<ByteArray>

    suspend fun delete(localFilePath: String): Result<Unit>

    suspend fun exists(localFilePath: String): Result<Boolean>

    /** Deletes copies left behind after the app was closed (a week old), except [keepPaths], which drafts still use. */
    suspend fun deleteStale(keepPaths: Set<String>): Result<Unit>
}
