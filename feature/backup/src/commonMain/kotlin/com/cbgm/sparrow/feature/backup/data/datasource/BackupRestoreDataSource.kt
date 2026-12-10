package com.cbgm.sparrow.feature.backup.data.datasource

import com.cbgm.sparrow.core.crypto.backup.BackupArchiveCipher
import com.cbgm.sparrow.core.util.id.IdGenerator
import com.cbgm.sparrow.data.database.backup.LocalDataSnapshot
import com.cbgm.sparrow.data.database.util.DatabaseConstants
import com.cbgm.sparrow.feature.backup.data.archive.BackupArchiveFormat
import com.cbgm.sparrow.feature.backup.data.archive.BackupArchiveFormat.readEntryBytes
import com.cbgm.sparrow.feature.backup.data.archive.BackupArchiveFormat.readEntryContent
import com.cbgm.sparrow.feature.backup.data.archive.BackupArchiveFormat.readEntryName
import com.cbgm.sparrow.feature.backup.data.model.BackupManifestDto
import com.cbgm.sparrow.feature.backup.data.model.GroupKeyDto
import com.cbgm.sparrow.feature.backup.data.model.OpenedBackupDto
import com.cbgm.sparrow.feature.backup.data.model.PreferenceEntryDto
import com.cbgm.sparrow.feature.backup.device.IdentityOnlyBackupCodec
import com.cbgm.sparrow.protocol.backup.BackupFromNewerAppException
import com.cbgm.sparrow.protocol.backup.BackupIdentityKeys
import com.cbgm.sparrow.protocol.backup.BackupRestoreSource
import com.cbgm.sparrow.protocol.backup.GroupKeyBackupSource
import com.cbgm.sparrow.protocol.backup.GroupKeyMaterial
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okio.Buffer
import okio.BufferedSource
import okio.FileSystem
import okio.ForwardingSource
import okio.Source
import okio.blackholeSink
import okio.buffer
import kotlin.io.encoding.Base64

/**
 * Reads the backup document the user picked, straight from where it is stored: a full backup or an older identity-only
 * one, and for a full backup puts its content back.
 */
internal class BackupRestoreDataSource(
    private val documents: BackupDocumentDataSource,
    private val cipher: BackupArchiveCipher,
    private val identityOnlyCodec: IdentityOnlyBackupCodec,
    private val snapshot: LocalDataSnapshot,
    private val preferences: BackupPreferencesDataSource,
    private val groupKeys: GroupKeyBackupSource
) : BackupRestoreSource {
    /** Opens [document] with [password]; nothing is stored. The caller wipes the returned keys. */
    suspend fun open(document: String, password: CharArray): OpenedBackupDto =
        withContext(Dispatchers.IO) {
            if (isFullBackup(document)) openFull(document, password) else openIdentityOnly(document, password)
        }

    override suspend fun readIdentityKeys(document: String, password: CharArray): BackupIdentityKeys =
        open(document, password).keys

    private fun isFullBackup(document: String): Boolean =
        documents.openSource(document).buffer().use { input ->
            input.request(BackupArchiveCipher.HEADER_BYTES.toLong()) &&
                cipher.isArchive(input.readByteArray(BackupArchiveCipher.HEADER_BYTES.toLong()))
        }

    private suspend fun openFull(document: String, password: CharArray): OpenedBackupDto =
        open(documents.openSource(document), password).use { archive ->
            check(archive.readEntryName() == BackupArchiveFormat.MANIFEST) { "The backup has no overview" }
            val manifest = json.decodeFromString<BackupManifestDto>(archive.readEntryBytes(MAX_SMALL_ENTRY).decodeToString())
            if (manifest.formatVersion > BackupManifestDto.FORMAT_VERSION ||
                manifest.databaseSchemaVersion > DatabaseConstants.SCHEMA_VERSION
            ) {
                throw BackupFromNewerAppException()
            }
            check(archive.readEntryName() == BackupArchiveFormat.IDENTITY_KEYS) { "The backup has no identity" }
            val keys = archive.readEntryBytes(IDENTITY_KEYS_BYTES.toLong())
            try {
                check(keys.size == IDENTITY_KEYS_BYTES) { "The backup's identity is damaged" }
                OpenedBackupDto(
                    keys = BackupIdentityKeys(
                        encryptionPublicKey = keys.copyOfRange(0, 32),
                        signingPublicKey = keys.copyOfRange(32, 64),
                        encryptionPrivateKey = keys.copyOfRange(64, 96),
                        signingPrivateKey = keys.copyOfRange(96, 160)
                    ),
                    manifest = manifest
                )
            } finally {
                keys.fill(0)
            }
        }

    private fun openIdentityOnly(document: String, password: CharArray): OpenedBackupDto {
        val bytes = documents.openSource(document).buffer().use { input ->
            val buffer = Buffer()
            while (input.read(buffer, MAX_IDENTITY_ONLY_BYTES + 1 - buffer.size) != -1L) {
                if (buffer.size > MAX_IDENTITY_ONLY_BYTES) {
                    buffer.clear()
                    throw IllegalArgumentException("The backup is too large")
                }
            }
            buffer.readByteArray()
        }
        return try {
            OpenedBackupDto(keys = identityOnlyCodec.decrypt(bytes, password), manifest = null)
        } finally {
            bytes.fill(0)
        }
    }

    /**
     * Restores group keys, settings this device has not set, the files and the database of a full backup. The database
     * replaces the current one at the next start. [onProgress] gets 0–100.
     */
    suspend fun restoreData(document: String, password: CharArray, onProgress: (Int) -> Unit) {
        withContext(Dispatchers.IO) {
            val counted = ProgressSource(documents.openSource(document), documents.size(document) ?: 0L, onProgress)
            val databaseCopy = snapshot.temporaryDirectory / "${IdGenerator.generate(prefix = "restore")}.db"
            var databaseKey: ByteArray? = null
            try {
                open(counted, password).use { archive ->
                    while (true) {
                        val name = archive.readEntryName() ?: break
                        when {
                            name == BackupArchiveFormat.GROUP_KEYS -> restoreGroupKeys(archive)
                            name == BackupArchiveFormat.PREFERENCES -> preferences.restore(
                                json.decodeFromString<List<PreferenceEntryDto>>(archive.readEntryBytes(MAX_PREFERENCES).decodeToString())
                            )
                            name == BackupArchiveFormat.DATABASE_KEY -> databaseKey = archive.readEntryBytes(MAX_SMALL_ENTRY)
                            name == BackupArchiveFormat.DATABASE ->
                                FileSystem.SYSTEM.sink(databaseCopy).buffer().use { sink -> archive.readEntryContent(sink) }
                            name.startsWith(BackupArchiveFormat.FILE_PREFIX) ->
                                snapshot.restoreStoredFile(name.removePrefix(BackupArchiveFormat.FILE_PREFIX)).buffer().use { sink ->
                                    archive.readEntryContent(sink)
                                }
                            // The overview and the identity keys were handled before the phone was verified.
                            else -> archive.readEntryContent(blackholeSink().buffer())
                        }
                    }
                }
                snapshot.prepareDatabaseRestore(databaseCopy, checkNotNull(databaseKey) { "The backup has no database key" })
                onProgress(PERCENT)
            } finally {
                databaseKey?.fill(0)
                FileSystem.SYSTEM.delete(databaseCopy, mustExist = false)
            }
        }
    }

    private suspend fun open(source: Source, password: CharArray): BufferedSource =
        cipher.decryptingSource(source, password).buffer()

    private suspend fun restoreGroupKeys(archive: BufferedSource) {
        val bytes = archive.readEntryBytes(MAX_GROUP_KEYS)
        val keys = json.decodeFromString<List<GroupKeyDto>>(bytes.decodeToString())
            .map { key -> GroupKeyMaterial(key.groupId, key.epoch, Base64.decode(key.key)) }
        bytes.fill(0)
        try {
            groupKeys.restoreKeys(keys)
        } finally {
            keys.forEach { key -> key.key.fill(0) }
        }
    }

    /** Reports how much of the file was read, in whole percent, below 100 until everything is in place. */
    private class ProgressSource(
        delegate: Source,
        private val total: Long,
        private val onProgress: (Int) -> Unit
    ) : ForwardingSource(delegate) {
        private var read = 0L
        private var reported = -1

        override fun read(sink: Buffer, byteCount: Long): Long {
            val count = super.read(sink, byteCount)
            if (count > 0 && total > 0) {
                read += count
                val percent = ((read * (PERCENT - 1)) / total).toInt()
                if (percent != reported) {
                    reported = percent
                    onProgress(percent)
                }
            }
            return count
        }
    }

    private companion object {
        const val IDENTITY_KEYS_BYTES = 160
        const val MAX_IDENTITY_ONLY_BYTES = 16_384L
        const val MAX_SMALL_ENTRY = 64L * 1024
        const val MAX_GROUP_KEYS = 16L * 1024 * 1024
        const val MAX_PREFERENCES = 16L * 1024 * 1024
        const val PERCENT = 100
        val json = Json { ignoreUnknownKeys = true }
    }
}
