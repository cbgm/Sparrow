package com.cbgm.sparrow.feature.contacts.data.datasource

import com.cbgm.sparrow.data.datastore.SparrowDataStore

/** Blocked contacts and the "block unknown invitations" switch, stored in the app's DataStore. */
internal class ContactBlocklistDataSource(
    private val dataStore: SparrowDataStore
) {
    suspend fun getBlockUnknownContactInvites(): Boolean = dataStore.getBoolean(KEY_BLOCK_UNKNOWN_CONTACT_INVITES)

    suspend fun setBlockUnknownContactInvites(enabled: Boolean) {
        dataStore.edit { putBoolean(KEY_BLOCK_UNKNOWN_CONTACT_INVITES, enabled) }
    }

    suspend fun getBlockedContactIds(): String? = dataStore.getString(KEY_BLOCKED_CONTACT_IDS)

    suspend fun setBlockedContactIds(contactIds: String) {
        dataStore.edit { putString(KEY_BLOCKED_CONTACT_IDS, contactIds) }
    }

    suspend fun clear() {
        dataStore.edit {
            removeBoolean(KEY_BLOCK_UNKNOWN_CONTACT_INVITES)
            removeString(KEY_BLOCKED_CONTACT_IDS)
        }
    }

    private companion object {
        // The keys keep their old "settings." prefix so blocks made before the move stay.
        const val KEY_BLOCK_UNKNOWN_CONTACT_INVITES = "settings.block_unknown_contact_invites"
        const val KEY_BLOCKED_CONTACT_IDS = "settings.blocked_contact_ids"
    }
}
