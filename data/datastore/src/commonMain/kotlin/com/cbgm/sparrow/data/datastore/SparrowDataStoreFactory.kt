package com.cbgm.sparrow.data.datastore

import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.PreferencesSerializer
import okio.FileSystem
import okio.Path.Companion.toPath

/**
 * Okio storage on every platform (the same file format as Android's own file storage). It replaces the file with an
 * atomic move, which also works on Windows, where the host tests run; Android's file storage renames, which Windows
 * refuses once the file exists.
 */
fun createSparrowDataStore(filePath: String): SparrowDataStore =
    SparrowDataStore(
        dataStore =
            PreferenceDataStoreFactory.create(
                storage =
                    OkioStorage(
                        fileSystem = FileSystem.SYSTEM,
                        serializer = PreferencesSerializer,
                        producePath = { filePath.toPath() }
                    )
            )
    )

const val SPARROW_DATA_STORE_FILE_NAME = "sparrow.preferences_pb"
