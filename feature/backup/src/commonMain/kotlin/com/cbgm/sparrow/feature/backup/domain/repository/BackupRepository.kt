package com.cbgm.sparrow.feature.backup.domain.repository

import com.cbgm.sparrow.feature.backup.domain.model.BackupContent
import com.cbgm.sparrow.feature.backup.domain.model.BackupOverview
import com.cbgm.sparrow.feature.backup.domain.model.LastBackup
import com.cbgm.sparrow.feature.backup.domain.model.OpenedBackup
import com.cbgm.sparrow.protocol.identity.LocalEncryptionKeyPair
import com.cbgm.sparrow.protocol.identity.LocalSigningKeyPair
import kotlinx.coroutines.flow.Flow

interface BackupRepository {
    fun observeLastBackup(): Flow<LastBackup?>

    suspend fun loadOverview(): Result<BackupOverview>

    /** Writes an encrypted backup of [content] to [destination], a document the user picked. */
    suspend fun create(
        content: BackupContent,
        password: CharArray,
        destination: String,
        encryptionKeyPair: LocalEncryptionKeyPair,
        signingKeyPair: LocalSigningKeyPair
    ): Result<Unit>

    /** Opens a backup [document] the user picked, full or identity-only; nothing is stored. */
    suspend fun open(document: String, password: CharArray): Result<OpenedBackup>

    /** Puts back everything but the identity from a full backup; [restartApp] has to follow. [onProgress] gets 0–100. */
    suspend fun restoreData(document: String, password: CharArray, onProgress: (Int) -> Unit): Result<Unit>

    fun restartApp()
}
