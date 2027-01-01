package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.data.datastore.SparrowDataStore
import com.cbgm.sparrow.feature.messaging.data.dto.CachedNodeDirectoryDto
import kotlinx.serialization.json.Json

internal class DataStoreNodeDirectoryCacheDataSource(
    private val dataStore: SparrowDataStore,
    private val json: Json
) : NodeDirectoryCacheDataSource {
    override suspend fun read(): CachedNodeDirectoryDto? =
        dataStore.getString(DIRECTORY_KEY)?.let { encoded ->
            safeSuspendCall(logFailure = false) { json.decodeFromString<CachedNodeDirectoryDto>(encoded) }
                .onFailure { error -> SparrowLog.error("DataStoreNodeDirectoryCacheDataSource", "Saved node directory could not be decoded", error) }
                .getOrNull()
        }

    override suspend fun write(directory: CachedNodeDirectoryDto) {
        dataStore.edit {
            putString(DIRECTORY_KEY, json.encodeToString(directory))
        }
    }

    private companion object {
        const val DIRECTORY_KEY = "transport.node_directory.signed_directory"
    }
}
