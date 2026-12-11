package com.cbgm.sparrow.feature.backup.data.datasource

import com.cbgm.sparrow.core.crypto.backup.BackupArchiveCipher
import com.cbgm.sparrow.core.crypto.backup.BackupPasswordException
import com.cbgm.sparrow.data.database.backup.DatabaseExport
import com.cbgm.sparrow.data.database.backup.LocalDataSnapshot
import com.cbgm.sparrow.data.database.backup.StoredFile
import com.cbgm.sparrow.data.database.util.DatabaseConstants
import com.cbgm.sparrow.data.datastore.createSparrowDataStore
import com.cbgm.sparrow.feature.backup.data.archive.BackupArchiveFormat
import com.cbgm.sparrow.feature.backup.data.archive.BackupArchiveFormat.writeEntry
import com.cbgm.sparrow.feature.backup.data.model.BackupManifestDto
import com.cbgm.sparrow.feature.backup.device.IdentityOnlyBackupCodec
import com.cbgm.sparrow.protocol.backup.BackupFromNewerAppException
import com.cbgm.sparrow.protocol.backup.BackupIdentityKeys
import com.cbgm.sparrow.protocol.backup.GroupKeyBackupSource
import com.cbgm.sparrow.protocol.backup.GroupKeyMaterial
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okio.Buffer
import okio.FileSystem
import okio.Path
import okio.Sink
import okio.Source
import okio.buffer
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class BackupRestoreDataSourceTest {
    private val documents = FakeDocuments()
    private val snapshot = FakeSnapshot()
    private val groupKeys = FakeGroupKeys()
    private val dataSource =
        BackupRestoreDataSource(
            documents = documents,
            cipher = FakeCipher(),
            identityOnlyCodec = FakeIdentityOnlyCodec(),
            snapshot = snapshot,
            preferences = BackupPreferencesDataSource(
                dataStore = createSparrowDataStore(
                    (FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "restore-test-${Random.nextLong()}.preferences_pb").toString()
                ),
                deviceBoundSources = emptyList()
            ),
            groupKeys = groupKeys
        )

    @Test
    fun opensFullBackupsAndOlderIdentityOnlyOnes() = runTest {
        documents.files["full"] = backup()
        documents.files["old"] = PASSWORD.encodeToByteArray()

        assertNotNull(dataSource.open("full", PASSWORD.toCharArray()).manifest)
        val old = dataSource.open("old", PASSWORD.toCharArray())
        assertNull(old.manifest)
        assertContentEquals(KEYS.copyOfRange(64, 96), old.keys.encryptionPrivateKey)
    }

    @Test
    fun previewReadsIdentityAndOverview() = runTest {
        documents.files["full"] = backup(conversationCount = 7)

        val opened = dataSource.open("full", PASSWORD.toCharArray())

        assertContentEquals(KEYS.copyOfRange(0, 32), opened.keys.encryptionPublicKey)
        assertContentEquals(KEYS.copyOfRange(96, 160), dataSource.readIdentityKeys("full", PASSWORD.toCharArray()).signingPrivateKey)
        assertEquals(7, opened.manifest?.conversationCount)
        assertEquals(true, opened.manifest?.includesMessages)
    }

    @Test
    fun wrongPasswordFails() = runTest {
        documents.files["full"] = backup()

        assertFailsWith<BackupPasswordException> { dataSource.open("full", "wrong".toCharArray()) }
    }

    @Test
    fun backupFromNewerAppIsRefused() = runTest {
        documents.files["full"] = backup(schemaVersion = DatabaseConstants.SCHEMA_VERSION + 1)

        assertFailsWith<BackupFromNewerAppException> { dataSource.open("full", PASSWORD.toCharArray()) }
    }

    @Test
    fun restoresFilesGroupKeysAndDatabase() = runTest {
        val picture = Random(5).nextBytes(200_000)
        documents.files["full"] = backup(file = "group-avatars/a.jpg" to picture)
        val progress = mutableListOf<Int>()

        dataSource.restoreData("full", PASSWORD.toCharArray()) { progress += it }

        assertContentEquals(picture, snapshot.restoredFiles.getValue("group-avatars/a.jpg").readByteArray())
        assertContentEquals("database".encodeToByteArray(), snapshot.restoredDatabase)
        assertContentEquals(byteArrayOf(9, 9), snapshot.restoredKey)
        assertEquals(listOf("group-1"), groupKeys.restored.map { it.groupId })
        assertEquals(100, progress.last())
        assertEquals(progress.sorted(), progress)
    }

    @Test
    fun identityOnlyBackupsAreLimitedInSize() = runTest {
        documents.files["old"] = ByteArray(16_385)

        assertFailsWith<IllegalArgumentException> { dataSource.open("old", PASSWORD.toCharArray()) }
    }

    private fun backup(
        schemaVersion: Int = DatabaseConstants.SCHEMA_VERSION,
        conversationCount: Int = 2,
        file: Pair<String, ByteArray>? = null
    ): ByteArray {
        val archive = Buffer()
        archive.writeEntry(
            BackupArchiveFormat.MANIFEST,
            Json.encodeToString(
                BackupManifestDto(
                    formatVersion = BackupManifestDto.FORMAT_VERSION,
                    createdAtEpochMilliseconds = 1L,
                    databaseSchemaVersion = schemaVersion,
                    includesMessages = true,
                    includesAttachments = false,
                    conversationCount = conversationCount
                )
            ).encodeToByteArray()
        )
        archive.writeEntry(BackupArchiveFormat.IDENTITY_KEYS, KEYS)
        archive.writeEntry(BackupArchiveFormat.GROUP_KEYS, "[{\"groupId\":\"group-1\",\"epoch\":1,\"key\":\"AAEC\"}]".encodeToByteArray())
        archive.writeEntry(BackupArchiveFormat.PREFERENCES, "[]".encodeToByteArray())
        archive.writeEntry(BackupArchiveFormat.DATABASE_KEY, byteArrayOf(9, 9))
        archive.writeEntry(BackupArchiveFormat.DATABASE, "database".encodeToByteArray())
        if (file != null) archive.writeEntry(BackupArchiveFormat.FILE_PREFIX + file.first, file.second)
        return MAGIC + PASSWORD.encodeToByteArray() + archive.readByteArray()
    }

    /** Stands in for the real cipher: a header, then the password, then the plain archive. */
    private class FakeCipher : BackupArchiveCipher {
        override suspend fun encryptingSink(sink: Sink, password: CharArray): Sink = sink

        override suspend fun decryptingSource(source: Source, password: CharArray): Source {
            val buffered = source.buffer()
            buffered.skip(MAGIC.size.toLong())
            if (buffered.readUtf8(PASSWORD.length.toLong()) != password.concatToString()) throw BackupPasswordException()
            return buffered
        }

        override fun isArchive(header: ByteArray): Boolean = header.contentEquals(MAGIC)
    }

    /** Stands in for the older format: the file holds just the password. */
    private class FakeIdentityOnlyCodec : IdentityOnlyBackupCodec {
        override fun decrypt(document: ByteArray, password: CharArray): BackupIdentityKeys {
            if (document.decodeToString() != password.concatToString()) throw IllegalArgumentException("Wrong password")
            return BackupIdentityKeys(
                KEYS.copyOfRange(0, 32),
                KEYS.copyOfRange(32, 64),
                KEYS.copyOfRange(64, 96),
                KEYS.copyOfRange(96, 160)
            )
        }
    }

    private class FakeDocuments : BackupDocumentDataSource {
        val files = mutableMapOf<String, ByteArray>()

        override fun openSink(destination: String): Sink = Buffer()

        override fun openSource(document: String): Source = Buffer().write(files.getValue(document))

        override fun size(document: String): Long? = files[document]?.size?.toLong()

        override fun delete(destination: String) = Unit
    }

    private class FakeSnapshot : LocalDataSnapshot {
        val restoredFiles = mutableMapOf<String, Buffer>()
        var restoredDatabase: ByteArray? = null
        var restoredKey: ByteArray? = null

        override suspend fun exportDatabase(target: Path, includeMessages: Boolean, includeAttachments: Boolean) =
            DatabaseExport(DatabaseConstants.SCHEMA_VERSION, ByteArray(0))

        override suspend fun conversationCount() = 0

        override suspend fun storedFiles(includeAttachments: Boolean) = emptyList<StoredFile>()

        override fun openStoredFile(relativePath: String): Source = Buffer()

        override suspend fun attachmentBytes() = 0L

        override val temporaryDirectory: Path = FileSystem.SYSTEM_TEMPORARY_DIRECTORY

        override suspend fun prepareDatabaseRestore(copy: Path, key: ByteArray) {
            restoredDatabase = FileSystem.SYSTEM.read(copy) { readByteArray() }
            restoredKey = key.copyOf()
        }

        override fun restoreStoredFile(relativePath: String): Sink = Buffer().also { restoredFiles[relativePath] = it }
    }

    private class FakeGroupKeys : GroupKeyBackupSource {
        val restored = mutableListOf<GroupKeyMaterial>()

        override suspend fun exportKeys() = emptyList<GroupKeyMaterial>()

        override suspend fun restoreKeys(keys: List<GroupKeyMaterial>) {
            restored += keys.map { GroupKeyMaterial(it.groupId, it.epoch, it.key.copyOf()) }
        }
    }

    private companion object {
        val MAGIC = "SPARROWB".encodeToByteArray()
        const val PASSWORD = "correct horse"
        val KEYS = ByteArray(160) { it.toByte() }
    }
}
