@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.cbgm.sparrow.data.database.backup

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.NativeSQLiteDriver
import androidx.sqlite.execSQL
import com.cbgm.sparrow.core.util.coroutines.ioDispatcher
import com.cbgm.sparrow.core.util.extensions.toHexString
import com.cbgm.sparrow.data.database.security.IosDatabaseKeyStorage
import com.cbgm.sparrow.data.database.security.RESTORED_DATABASE_SUFFIX
import com.cbgm.sparrow.data.database.util.DatabaseConstants
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.Sink
import okio.Source
import platform.Foundation.NSTemporaryDirectory
import platform.Security.SecRandomCopyBytes
import platform.Security.errSecSuccess
import platform.Security.kSecRandomDefault

/**
 * The iOS counterpart of AndroidLocalDataSnapshot. It reads the database through a second SQLCipher connection beside
 * Room's: SQLite's WAL mode lets it read a consistent state while the app keeps writing. Sparrow's files are not
 * encrypted on iOS (iOS Data Protection covers them), so they are read and written through [fileSystem] as they are.
 */
internal class IosLocalDataSnapshot(
    private val databasePath: String,
    private val filesDirectory: Path,
    private val keyStorage: IosDatabaseKeyStorage,
    private val fileSystem: FileSystem
) : LocalDataSnapshot {
    private val driver = NativeSQLiteDriver()

    override val temporaryDirectory: Path get() = NSTemporaryDirectory().toPath()

    override suspend fun exportDatabase(target: Path, includeMessages: Boolean, includeAttachments: Boolean): DatabaseExport =
        withContext(ioDispatcher) {
            val source = openDatabase()
            val exportKey = randomKey()
            try {
                FileSystem.SYSTEM.delete(target, mustExist = false)
                val version = source.userVersion()
                source.execSQL("ATTACH DATABASE ${sqlString(target.toString())} AS backup KEY ${sqlString(rawKey(exportKey))}")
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
        withContext(ioDispatcher) {
            val connection = openDatabase()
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
        withContext(ioDispatcher) {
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
        withContext(ioDispatcher) {
            filesUnder(filesDirectory / ATTACHMENT_ROOT).sumOf { path -> fileSystem.metadata(path).size ?: 0L }
        }

    override suspend fun prepareDatabaseRestore(copy: Path, key: ByteArray) {
        withContext(ioDispatcher) {
            val restored = (databasePath + RESTORED_DATABASE_SUFFIX).toPath()
            FileSystem.SYSTEM.delete(restored, mustExist = false)
            // On a fresh install the database may not have been opened yet, so there may be no key so far.
            val deviceKey = keyStorage.awaitKey() ?: keyStorage.createKey()
            val target = try {
                open(restored.toString(), deviceKey)
            } finally {
                deviceKey.fill(0)
            }
            try {
                target.execSQL("ATTACH DATABASE ${sqlString(copy.toString())} AS backup KEY ${sqlString(rawKey(key))}")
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
                FileSystem.SYSTEM.delete(restored, mustExist = false)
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

    /** The app's database, opened with this device's key. */
    private fun openDatabase(): SQLiteConnection {
        val databaseKey = checkNotNull(keyStorage.awaitKey()) { "The database key is not available" }
        try {
            return open(databasePath, databaseKey)
        } finally {
            databaseKey.fill(0)
        }
    }

    private fun open(path: String, key: ByteArray): SQLiteConnection {
        val connection = driver.open(path)
        try {
            connection.execSQL("PRAGMA key = ${sqlString(rawKey(key))}")
            // Fails here, not later, when the key does not fit the file.
            connection.prepare("SELECT count(*) FROM sqlite_master").use { statement -> statement.step() }
            return connection
        } catch (error: Throwable) {
            connection.close()
            throw error
        }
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

        /** The attachments' cache files. */
        const val ATTACHMENT_ROOT = "message-attachments"

        /** Profile pictures and group avatars: small, and gone for good without them. */
        val BACKED_UP_ROOTS = listOf("remote-profile-pictures", "profile-picture.jpg", "group-avatars")

        /** Everything that belongs to messages; conversations, contacts and groups stay. */
        val MESSAGE_TABLES = listOf(
            "message_reactions",
            "message_recipient_states",
            "message_safety_assessments",
            "message_search_embeddings",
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

        /** SQLCipher's raw key form: the key is used directly, without the slow passphrase derivation. */
        fun rawKey(key: ByteArray): String = "x'${key.toHexString()}'"

        fun sqlString(value: String): String = "'" + value.replace("'", "''") + "'"

        fun randomKey(): ByteArray {
            val bytes = ByteArray(KEY_SIZE)
            val status = bytes.usePinned { pinned -> SecRandomCopyBytes(kSecRandomDefault, KEY_SIZE.toULong(), pinned.addressOf(0)) }
            check(status == errSecSuccess) { "The system random generator failed ($status)" }
            return bytes
        }
    }
}
