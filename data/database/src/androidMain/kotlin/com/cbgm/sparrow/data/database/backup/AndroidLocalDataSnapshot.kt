package com.cbgm.sparrow.data.database.backup

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.cbgm.sparrow.core.util.extensions.toHexString
import com.cbgm.sparrow.data.database.security.AndroidDatabaseKeyStorage
import com.cbgm.sparrow.data.database.security.DatabaseFiles
import com.cbgm.sparrow.data.database.util.DatabaseConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.zetetic.database.sqlcipher.driver.SQLCipherDriver
import okio.FileSystem
import okio.Path
import okio.Sink
import okio.Source
import java.io.File
import java.security.SecureRandom

/**
 * Reads the database through a second SQLCipher connection beside Room's: SQLite's WAL mode lets it read a consistent
 * state while the app keeps writing. Files are read through [fileSystem], which decrypts them.
 */
internal class AndroidLocalDataSnapshot(
    private val databaseFile: File,
    private val filesDirectory: Path,
    private val cacheDirectory: Path,
    private val keyStorage: AndroidDatabaseKeyStorage,
    private val fileSystem: FileSystem
) : LocalDataSnapshot {
    override val temporaryDirectory: Path get() = cacheDirectory

    override suspend fun exportDatabase(target: Path, includeMessages: Boolean, includeAttachments: Boolean): DatabaseExport =
        withContext(Dispatchers.IO) {
            val databaseKey = checkNotNull(keyStorage.awaitKey()) { "The database key is not available" }
            val exportKey = ByteArray(KEY_SIZE).also(SecureRandom()::nextBytes)
            val source = SQLCipherDriver(rawKey(databaseKey), null, null).open(databaseFile.path)
            databaseKey.fill(0)
            try {
                FileSystem.SYSTEM.delete(target, mustExist = false)
                val version = source.userVersion()
                source.execSQL("ATTACH DATABASE ${sqlString(target.toString())} AS backup KEY ${sqlString(rawKey(exportKey).decodeToString())}")
                try {
                    source.execSQL("BEGIN")
                    source.prepare("SELECT sqlcipher_export('backup')").use { statement -> statement.step() }
                    source.execSQL("COMMIT")
                    source.execSQL("PRAGMA backup.user_version = $version")
                    if (!includeMessages) {
                        MESSAGE_TABLES.forEach { table -> source.execSQL("DELETE FROM backup.$table") }
                        source.execSQL("UPDATE backup.conversations SET unseenLocalMessageCount = 0")
                    } else if (!includeAttachments) {
                        source.execSQL("UPDATE backup.message_blobs SET localFilePath = NULL")
                    }
                } finally {
                    source.execSQL("DETACH DATABASE backup")
                }
                DatabaseExport(schemaVersion = version.toInt(), key = exportKey)
            } catch (error: Throwable) {
                exportKey.fill(0)
                FileSystem.SYSTEM.delete(target, mustExist = false)
                throw error
            } finally {
                source.close()
            }
        }

    override suspend fun conversationCount(): Int =
        withContext(Dispatchers.IO) {
            val databaseKey = checkNotNull(keyStorage.awaitKey()) { "The database key is not available" }
            val connection = SQLCipherDriver(rawKey(databaseKey), null, null).open(databaseFile.path)
            databaseKey.fill(0)
            try {
                connection.prepare("SELECT count(*) FROM conversations WHERE isVisible = 1").use { statement ->
                    statement.step()
                    statement.getLong(0).toInt()
                }
            } finally {
                connection.close()
            }
        }

    override suspend fun storedFiles(includeAttachments: Boolean): List<StoredFile> =
        withContext(Dispatchers.IO) {
            val roots = if (includeAttachments) BACKED_UP_ROOTS + ATTACHMENT_ROOT else BACKED_UP_ROOTS
            roots.flatMap { root -> filesUnder(filesDirectory / root) }
                .map { path ->
                    StoredFile(
                        relativePath = path.relativeTo(filesDirectory).toString(),
                        byteSize = fileSystem.metadata(path).size ?: 0L
                    )
                }
        }

    override fun openStoredFile(relativePath: String): Source {
        val path = filesDirectory / relativePath
        require(path.normalized().toString().startsWith(filesDirectory.normalized().toString())) { "Not a stored file" }
        return fileSystem.source(path)
    }

    override suspend fun attachmentBytes(): Long =
        withContext(Dispatchers.IO) {
            filesUnder(filesDirectory / ATTACHMENT_ROOT).sumOf { path -> fileSystem.metadata(path).size ?: 0L }
        }

    override suspend fun prepareDatabaseRestore(copy: Path, key: ByteArray) {
        withContext(Dispatchers.IO) {
            val restored = DatabaseFiles(databaseFile).restored
            restored.delete()
            // On a fresh install the database may not have been opened yet, so there may be no key so far.
            val deviceKey = keyStorage.awaitKey() ?: keyStorage.createKey()
            val target = SQLCipherDriver(rawKey(deviceKey), null, null).open(restored.path)
            deviceKey.fill(0)
            try {
                target.execSQL("ATTACH DATABASE ${sqlString(copy.toString())} AS backup KEY ${sqlString(rawKey(key).decodeToString())}")
                try {
                    val version = target.prepare("PRAGMA backup.user_version").use { statement ->
                        statement.step()
                        statement.getLong(0)
                    }
                    check(version in 1..DatabaseConstants.SCHEMA_VERSION.toLong()) {
                        "The backup's database schema $version does not fit this app (${DatabaseConstants.SCHEMA_VERSION})"
                    }
                    target.prepare("SELECT sqlcipher_export('main', 'backup')").use { statement -> statement.step() }
                    target.execSQL("PRAGMA main.user_version = $version")
                } finally {
                    target.execSQL("DETACH DATABASE backup")
                }
            } catch (error: Throwable) {
                target.close()
                restored.delete()
                throw error
            }
            target.close()
        }
    }

    override fun restoreStoredFile(relativePath: String): Sink {
        val path = filesDirectory / relativePath
        val root = relativePath.substringBefore('/')
        require(".." !in relativePath.split('/') && (root in BACKED_UP_ROOTS || root == ATTACHMENT_ROOT)) {
            "Not a file a backup may restore: $relativePath"
        }
        path.parent?.let(fileSystem::createDirectories)
        return fileSystem.sink(path)
    }

    private fun filesUnder(root: Path): List<Path> =
        when {
            !fileSystem.exists(root) -> emptyList()
            fileSystem.metadata(root).isRegularFile -> listOf(root)
            else -> fileSystem.listRecursively(root).filter { path -> fileSystem.metadata(path).isRegularFile }.toList()
        }

    private fun SQLiteConnection.userVersion(): Long = prepare("PRAGMA user_version").use { statement ->
        statement.step()
        statement.getLong(0)
    }

    private companion object {
        const val KEY_SIZE = 32

        /** The attachments' cache files; their saved copies in "Sparrow" are made again from them. */
        const val ATTACHMENT_ROOT = "message-attachments"

        /** Profile pictures and group avatars: small, and gone for good without them. */
        val BACKED_UP_ROOTS = listOf("remote-profile-pictures", "profile-picture.jpg", "group-avatars")

        /** Everything that belongs to messages; conversations, contacts and groups stay. */
        val MESSAGE_TABLES = listOf(
            "message_reactions",
            "message_recipient_states",
            "message_safety_assessments",
            "message_search_embeddings",
            "message_structured",
            "message_text",
            "voice_transcripts",
            "link_previews",
            "message_blobs",
            "message_parts",
            "attachment_message_contexts",
            "group_pins",
            "parked_message_operations",
            "protocol_outbox_failure_events",
            "protocol_outbox",
            "messages"
        )

        fun rawKey(key: ByteArray): ByteArray = "x'${key.toHexString()}'".encodeToByteArray()

        fun sqlString(value: String): String = "'" + value.replace("'", "''") + "'"
    }
}
