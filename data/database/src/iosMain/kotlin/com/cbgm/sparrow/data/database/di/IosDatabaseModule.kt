package com.cbgm.sparrow.data.database.di

import com.cbgm.sparrow.core.util.device.applicationSupportPath
import com.cbgm.sparrow.data.database.SparrowDatabase
import com.cbgm.sparrow.data.database.backup.IosLocalDataSnapshot
import com.cbgm.sparrow.data.database.backup.LocalDataSnapshot
import com.cbgm.sparrow.data.database.device.buildSparrowDatabase
import com.cbgm.sparrow.data.database.device.createIosDatabaseBuilder
import com.cbgm.sparrow.data.database.device.iosDatabasePath
import com.cbgm.sparrow.data.database.security.DatabaseKeyProtection
import com.cbgm.sparrow.data.database.security.IosDatabaseKeyStorage
import com.cbgm.sparrow.data.database.security.IosEncryptedDatabaseDriver
import com.cbgm.sparrow.data.database.security.IosEncryptedFileSystem
import com.cbgm.sparrow.data.database.security.IosStoredFileEncryption
import com.cbgm.sparrow.data.database.security.StoredFileEncryption
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import org.koin.dsl.module

// The files of MessageAttachmentFileDataSource, IosMediaSelectionFileDataSource, ProfilePictureFileDataSource and
// GroupAvatarFileStore. DataStore files stay outside: DataStore reads them itself.
private fun storedFileRoots(filesDirectory: Path): List<Path> =
    listOf(
        "message-attachments",
        "Sparrow",
        "sparrow-pending-media",
        "remote-profile-pictures",
        "profile-picture.jpg",
        "group-avatars"
    ).map { name -> filesDirectory / name }

/** iOS database dependency graph; the counterpart of androidDatabaseModule. */
val iosDatabaseModule =
    module {
        includes(databaseModule)

        single { IosDatabaseKeyStorage() }

        single<DatabaseKeyProtection> { get<IosDatabaseKeyStorage>() }

        // Every private file of Sparrow goes through this file system and is stored encrypted.
        single {
            IosEncryptedFileSystem(
                delegate = FileSystem.SYSTEM,
                fileKey = get<IosDatabaseKeyStorage>()::awaitFileKey
            )
        }

        single<FileSystem> { get<IosEncryptedFileSystem>() }

        single<StoredFileEncryption> {
            IosStoredFileEncryption(fileSystem = get(), roots = storedFileRoots(applicationSupportPath().toPath()))
        }

        single<LocalDataSnapshot> {
            IosLocalDataSnapshot(
                databasePath = iosDatabasePath(),
                filesDirectory = applicationSupportPath().toPath(),
                keyStorage = get(),
                fileSystem = get()
            )
        }

        single<SparrowDatabase> {
            buildSparrowDatabase(
                builder = createIosDatabaseBuilder(),
                driver = IosEncryptedDatabaseDriver(keyStorage = get())
            )
        }
    }
