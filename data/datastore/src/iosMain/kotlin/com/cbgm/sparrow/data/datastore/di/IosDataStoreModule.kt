package com.cbgm.sparrow.data.datastore.di

import com.cbgm.sparrow.core.util.device.applicationSupportPath
import com.cbgm.sparrow.data.datastore.SPARROW_DATA_STORE_FILE_NAME
import com.cbgm.sparrow.data.datastore.createSparrowDataStore
import com.cbgm.sparrow.data.datastore.group.GroupAvatarFileStore
import org.koin.dsl.module

// One per process, not per dependency injection start: DataStore allows only one instance per file, and a reload inside
// the running app (AppReload.kt, after a restore) starts dependency injection again.
private val processDataStore by lazy {
    createSparrowDataStore(filePath = "${applicationSupportPath()}/$SPARROW_DATA_STORE_FILE_NAME")
}

/** The iOS counterpart of androidDataStoreModule; both files live in the app's Application Support folder. */
val iosDataStoreModule =
    module {
        single { processDataStore }
        single {
            GroupAvatarFileStore(
                rootDirectory = applicationSupportPath(),
                cryptoHash = get(),
                fileSystem = get()
            )
        }
    }
