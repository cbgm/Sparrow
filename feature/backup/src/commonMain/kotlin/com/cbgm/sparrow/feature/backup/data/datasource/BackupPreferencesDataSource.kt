package com.cbgm.sparrow.feature.backup.data.datasource

import com.cbgm.sparrow.data.datastore.SparrowDataStore
import com.cbgm.sparrow.feature.backup.data.model.PreferenceEntryDto
import com.cbgm.sparrow.protocol.backup.DeviceBoundPreferenceSource

/** The app's settings for a backup and back, without those locked to a device's key store. */
internal class BackupPreferencesDataSource(
    private val dataStore: SparrowDataStore,
    private val deviceBoundSources: List<DeviceBoundPreferenceSource>
) {
    suspend fun export(): List<PreferenceEntryDto> =
        dataStore.entries()
            .filterKeys(::isPortable)
            .mapNotNull { (key, value) ->
                when (value) {
                    is String -> PreferenceEntryDto(key, PreferenceEntryDto.TYPE_STRING, value)
                    is Long -> PreferenceEntryDto(key, PreferenceEntryDto.TYPE_LONG, value.toString())
                    is Boolean -> PreferenceEntryDto(key, PreferenceEntryDto.TYPE_BOOLEAN, value.toString())
                    else -> null
                }
            }

    /** Settings from a backup, only where this device has not set them yet. */
    suspend fun restore(entries: List<PreferenceEntryDto>) {
        dataStore.putMissing(
            entries.filter { entry -> isPortable(entry.key) }.mapNotNull { entry ->
                when (entry.type) {
                    PreferenceEntryDto.TYPE_STRING -> entry.key to entry.value
                    PreferenceEntryDto.TYPE_LONG -> entry.value.toLongOrNull()?.let { value -> entry.key to value }
                    PreferenceEntryDto.TYPE_BOOLEAN -> entry.value.toBooleanStrictOrNull()?.let { value -> entry.key to value }
                    else -> null
                }
            }.toMap()
        )
    }

    private fun isPortable(key: String): Boolean =
        deviceBoundSources.none { source -> source.keyPrefixes.any(key::startsWith) }
}
