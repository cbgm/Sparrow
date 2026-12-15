package com.cbgm.sparrow.feature.contacts.data.datasource

import com.cbgm.sparrow.data.datastore.SparrowDataStore

// TODO: Remove two releases after 1.0.0 (see RepairPhoneNumberDisplayNamesStartupTask).

/** Remembers one-time repairs of stored contacts, so they don't run again on every app start. */
internal class ContactMaintenanceDataSource(
    private val dataStore: SparrowDataStore
) {
    suspend fun isPhoneNumberDisplayNameRepairDone(): Boolean =
        dataStore.getBoolean(KEY_PHONE_NUMBER_DISPLAY_NAME_REPAIR_DONE)

    suspend fun markPhoneNumberDisplayNameRepairDone() {
        dataStore.edit { putBoolean(KEY_PHONE_NUMBER_DISPLAY_NAME_REPAIR_DONE, true) }
    }

    private companion object {
        const val KEY_PHONE_NUMBER_DISPLAY_NAME_REPAIR_DONE = "contacts.phone_number_display_name_repair_done"
    }
}
