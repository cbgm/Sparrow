package com.cbgm.sparrow.feature.backup.domain.repository

import com.cbgm.sparrow.feature.backup.domain.model.BackupContent
import com.cbgm.sparrow.feature.backup.domain.model.BackupOverview
import com.cbgm.sparrow.feature.backup.domain.model.BackupOwner
import com.cbgm.sparrow.feature.backup.domain.model.LastBackup
import com.cbgm.sparrow.feature.backup.domain.model.OpenedBackup
import com.cbgm.sparrow.feature.identity.domain.model.IdentityKeyMaterial
import com.cbgm.sparrow.feature.membership.domain.model.GroupKeyMaterial
import com.cbgm.sparrow.protocol.identity.LocalEncryptionKeyPair
import com.cbgm.sparrow.protocol.identity.LocalSigningKeyPair
import kotlinx.coroutines.flow.Flow

interface BackupRepository {
    fun observeLastBackup(): Flow<LastBackup?>

    suspend fun loadOverview(): Result<BackupOverview>

    /** The address for a backup [fileName] that is shared instead of saved. */
    suspend fun shareDestination(fileName: String): Result<String>

    /** Writes an encrypted backup of [content] and its [owner] to [destination], a document the user picked. */
    suspend fun create(
        content: BackupContent,
        owner: BackupOwner?,
        password: CharArray,
        destination: String,
        encryptionKeyPair: LocalEncryptionKeyPair,
        signingKeyPair: LocalSigningKeyPair,
        groupKeys: List<GroupKeyMaterial>
    ): Result<Unit>

    /** Only the identity keys of a backup [document], full or identity-only, of any version; nothing is stored. */
    suspend fun readIdentityKeys(document: String, password: CharArray): Result<IdentityKeyMaterial>

    /** Opens a backup [document] the user picked, full or identity-only; nothing is stored. */
    suspend fun open(document: String, password: CharArray): Result<OpenedBackup>

    /**
     * Puts back everything but the identity and the group keys from a full backup and returns the group keys for the
     * key store; [restartApp] has to follow. [onProgress] gets 0–100.
     */
    suspend fun restoreData(document: String, password: CharArray, onProgress: (Int) -> Unit): Result<List<GroupKeyMaterial>>

    fun restartApp()
}
