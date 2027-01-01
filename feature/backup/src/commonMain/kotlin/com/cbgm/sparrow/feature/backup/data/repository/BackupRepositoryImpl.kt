package com.cbgm.sparrow.feature.backup.data.repository

import com.cbgm.sparrow.core.crypto.backup.BackupArchiveCipher
import com.cbgm.sparrow.core.crypto.key.LocalEncryptionKeyPair
import com.cbgm.sparrow.core.crypto.key.LocalSigningKeyPair
import com.cbgm.sparrow.core.util.coroutines.ioDispatcher
import com.cbgm.sparrow.core.util.id.IdGenerator
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.data.database.backup.LocalDataSnapshot
import com.cbgm.sparrow.data.database.util.DatabaseConstants
import com.cbgm.sparrow.feature.backup.data.datasource.BackupArchiveDataSource
import com.cbgm.sparrow.feature.backup.data.datasource.BackupArchiveDataSource.writeEntry
import com.cbgm.sparrow.feature.backup.data.datasource.BackupDocumentDataSource
import com.cbgm.sparrow.feature.backup.data.datasource.BackupPreferencesDataSource
import com.cbgm.sparrow.feature.backup.data.datasource.BackupRestoreDataSource
import com.cbgm.sparrow.feature.backup.data.datasource.BackupStatusDataSource
import com.cbgm.sparrow.feature.backup.data.dto.BackupIdentityKeysDto
import com.cbgm.sparrow.feature.backup.data.dto.BackupManifestDto
import com.cbgm.sparrow.feature.backup.data.dto.GroupKeyDto
import com.cbgm.sparrow.feature.backup.device.AppRestarter
import com.cbgm.sparrow.feature.backup.domain.model.BackupContent
import com.cbgm.sparrow.feature.backup.domain.model.BackupFromOlderAppException
import com.cbgm.sparrow.feature.backup.domain.model.BackupOverview
import com.cbgm.sparrow.feature.backup.domain.model.BackupOwner
import com.cbgm.sparrow.feature.backup.domain.model.LastBackup
import com.cbgm.sparrow.feature.backup.domain.model.OpenedBackup
import com.cbgm.sparrow.feature.backup.domain.repository.BackupRepository
import com.cbgm.sparrow.feature.identity.domain.model.IdentityKeyMaterial
import com.cbgm.sparrow.feature.identity.domain.model.PublicIdentity
import com.cbgm.sparrow.feature.membership.domain.model.GroupKeyMaterial
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okio.BufferedSink
import okio.FileSystem
import okio.buffer
import okio.use
import kotlin.io.encoding.Base64

internal class BackupRepositoryImpl(
    private val snapshot: LocalDataSnapshot,
    private val preferences: BackupPreferencesDataSource,
    private val status: BackupStatusDataSource,
    private val documents: BackupDocumentDataSource,
    private val cipher: BackupArchiveCipher,
    private val restore: BackupRestoreDataSource,
    private val restarter: AppRestarter
) : BackupRepository {
    private val logger = SparrowLog.withTag("BackupRepository")

    override fun observeLastBackup(): Flow<LastBackup?> = status.observeLastBackup()

    override suspend fun loadOverview(): Result<BackupOverview> =
        safeSuspendCall {
            BackupOverview(
                conversationCount = snapshot.conversationCount(),
                attachmentBytes = snapshot.attachmentBytes()
            )
        }

    override suspend fun shareDestination(fileName: String): Result<String> =
        safeSuspendCall { withContext(ioDispatcher) { documents.shareDestination(fileName) } }

    override suspend fun create(
        content: BackupContent,
        owner: BackupOwner?,
        password: CharArray,
        destination: String,
        encryptionKeyPair: LocalEncryptionKeyPair,
        signingKeyPair: LocalSigningKeyPair,
        groupKeys: List<GroupKeyMaterial>
    ): Result<Unit> =
        safeSuspendCall {
            withContext(ioDispatcher) {
                val databaseCopy = snapshot.temporaryDirectory / "${IdGenerator.generate(prefix = "backup")}.db"
                try {
                    val createdAt = SystemClock.nowEpochMilliseconds()
                    cipher.encryptingSink(documents.openSink(destination), password).buffer().use { archive ->
                        writeArchive(archive, content, owner, databaseCopy, createdAt, encryptionKeyPair, signingKeyPair, groupKeys)
                    }
                    status.save(LastBackup(createdAt, content.includeMessages, content.includeAttachments))
                } catch (error: Throwable) {
                    safeCall(logFailure = false) { documents.delete(destination) }
                    throw error
                } finally {
                    FileSystem.SYSTEM.delete(databaseCopy, mustExist = false)
                }
            }
        }.onFailure { error ->
            logger.error(error) { "Could not create the backup" }
        }

    private suspend fun writeArchive(
        archive: BufferedSink,
        content: BackupContent,
        owner: BackupOwner?,
        databaseCopy: okio.Path,
        createdAt: Long,
        encryptionKeyPair: LocalEncryptionKeyPair,
        signingKeyPair: LocalSigningKeyPair,
        groupKeys: List<GroupKeyMaterial>
    ) {
        val database = snapshot.exportDatabase(databaseCopy, content.includeMessages, content.includeAttachments)
        try {
            val manifest = BackupManifestDto(
                formatVersion = BackupManifestDto.FORMAT_VERSION,
                createdAtEpochMilliseconds = createdAt,
                databaseSchemaVersion = database.schemaVersion,
                includesMessages = content.includeMessages,
                includesAttachments = content.includeAttachments,
                conversationCount = snapshot.conversationCount(),
                ownerPhoneNumber = owner?.phoneNumber,
                ownerName = owner?.name
            )
            archive.writeEntry(BackupArchiveDataSource.MANIFEST, json.encodeToString(manifest).encodeToByteArray())
            writeIdentityKeys(archive, encryptionKeyPair, signingKeyPair)
            writeGroupKeys(archive, groupKeys)
            archive.writeEntry(BackupArchiveDataSource.PREFERENCES, json.encodeToString(preferences.export()).encodeToByteArray())
            archive.writeEntry(BackupArchiveDataSource.DATABASE_KEY, database.key)
            FileSystem.SYSTEM.source(databaseCopy).use { source -> archive.writeEntry(BackupArchiveDataSource.DATABASE, source) }
            snapshot.storedFiles(content.includeAttachments).forEach { file ->
                snapshot.openStoredFile(file.relativePath).use { source ->
                    archive.writeEntry(BackupArchiveDataSource.FILE_PREFIX + file.relativePath, source)
                }
            }
        } finally {
            database.key.fill(0)
        }
    }

    override suspend fun readIdentityKeys(document: String, password: CharArray): Result<IdentityKeyMaterial> =
        safeSuspendCall(logFailure = false) { restore.open(document, password).keys.toIdentityKeyMaterial() }

    override suspend fun open(document: String, password: CharArray): Result<OpenedBackup> =
        safeSuspendCall(logFailure = false) {
            val opened = restore.open(document, password)
            val keys = opened.keys.toIdentityKeyMaterial()
            val manifest = opened.manifest ?: return@safeSuspendCall OpenedBackup.IdentityOnly(keys)
            // Without database migrations, only a backup of this version's database can be opened after the restart.
            if (manifest.databaseSchemaVersion < DatabaseConstants.SCHEMA_VERSION) {
                keys.wipe()
                throw BackupFromOlderAppException()
            }
            OpenedBackup.Full(
                keys = keys,
                conversationCount = manifest.conversationCount,
                includesMessages = manifest.includesMessages,
                includesAttachments = manifest.includesAttachments,
                owner = manifest.ownerPhoneNumber?.takeIf(String::isNotBlank)?.let { phoneNumber ->
                    BackupOwner(phoneNumber = phoneNumber, name = manifest.ownerName.orEmpty())
                }
            )
        }

    override suspend fun restoreData(
        document: String,
        password: CharArray,
        onProgress: (Int) -> Unit
    ): Result<List<GroupKeyMaterial>> = safeSuspendCall { restore.restoreData(document, password, onProgress) }

    override fun restartApp() = restarter.restart()

    /** Public and private keys in the order: encryption public, signing public, encryption private, signing private. */
    private fun writeIdentityKeys(
        archive: BufferedSink,
        encryption: LocalEncryptionKeyPair,
        signing: LocalSigningKeyPair
    ) {
        val material = encryption.publicKey + signing.publicKey + encryption.privateKey + signing.privateKey
        try {
            archive.writeEntry(BackupArchiveDataSource.IDENTITY_KEYS, material)
        } finally {
            material.fill(0)
            encryption.privateKey.fill(0)
            signing.privateKey.fill(0)
        }
    }

    private fun BackupIdentityKeysDto.toIdentityKeyMaterial(): IdentityKeyMaterial =
        IdentityKeyMaterial(
            publicIdentity = PublicIdentity(encryptionPublicKey, signingPublicKey),
            encryptionPrivateKey = encryptionPrivateKey,
            signingPrivateKey = signingPrivateKey
        )

    private fun writeGroupKeys(archive: BufferedSink, keys: List<GroupKeyMaterial>) {
        try {
            val entries = keys.map { key -> GroupKeyDto(key.groupId, key.epoch, Base64.encode(key.key)) }
            archive.writeEntry(BackupArchiveDataSource.GROUP_KEYS, json.encodeToString(entries).encodeToByteArray())
        } finally {
            keys.forEach { key -> key.key.fill(0) }
        }
    }

    private companion object {
        val json = Json { encodeDefaults = true }
    }
}
