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
import com.cbgm.sparrow.data.database.security.IosStoredFileEncryption
import com.cbgm.sparrow.data.database.security.StoredFileEncryption
import okio.FileSystem
import okio.Path.Companion.toPath
import org.koin.dsl.module

/** iOS database dependency graph; the counterpart of androidDatabaseModule. */
val iosDatabaseModule =
    module {
        includes(databaseModule)

        single { IosDatabaseKeyStorage() }

        single<DatabaseKeyProtection> { get<IosDatabaseKeyStorage>() }

        // Sparrow's private files are not encrypted on iOS yet (Android: EncryptedFileSystem); iOS Data Protection
        // encrypts them while the phone is locked until its first unlock.
        single<FileSystem> { FileSystem.SYSTEM }

        single<StoredFileEncryption> { IosStoredFileEncryption() }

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
