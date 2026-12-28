package com.cbgm.sparrow.data.datastore.di

import com.cbgm.sparrow.core.util.device.applicationSupportPath
import com.cbgm.sparrow.data.datastore.SPARROW_DATA_STORE_FILE_NAME
import com.cbgm.sparrow.data.datastore.createSparrowDataStore
import com.cbgm.sparrow.data.datastore.group.GroupAvatarFileStore
import org.koin.dsl.module

/** The iOS counterpart of androidDataStoreModule; both files live in the app's Application Support folder. */
val iosDataStoreModule =
    module {
        single {
            createSparrowDataStore(filePath = "${applicationSupportPath()}/$SPARROW_DATA_STORE_FILE_NAME")
        }
        single {
            GroupAvatarFileStore(
                rootDirectory = applicationSupportPath(),
                cryptoHash = get(),
                fileSystem = get()
            )
        }
    }
