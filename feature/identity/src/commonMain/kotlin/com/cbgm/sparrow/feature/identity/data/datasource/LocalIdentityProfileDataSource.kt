package com.cbgm.sparrow.feature.identity.data.datasource

import com.cbgm.sparrow.core.util.phone.PhoneNumberNormalizer
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.data.datastore.SparrowDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class LocalIdentityProfileDataSource(
    private val dataStore: SparrowDataStore,
    private val phoneNumberNormalizer: PhoneNumberNormalizer
) {
    fun observePhoneNumber(): Flow<String?> = dataStore.observeString(LOCAL_PHONE_NUMBER)

    suspend fun loadPhoneName(): Pair<String, String>? {
        val phone = dataStore.getString(LOCAL_PHONE_NUMBER)
        val name = dataStore.getString(LOCAL_NAME)
        return if (phone == null || name == null) null else phone to name
    }

    suspend fun loadPhoneNumber(): String? = dataStore.getString(LOCAL_PHONE_NUMBER)

    suspend fun savePhoneName(
        phoneNumber: String,
        name: String
    ) {
        dataStore.edit {
            putString(LOCAL_PHONE_NUMBER, phoneNumber)
            putString(LOCAL_NAME, name)
        }
    }

    /** Replaces the number and remembers that contacts still have to be told ([observePhoneNumberToAnnounce]). */
    suspend fun changePhoneNumber(
        phoneNumber: String,
        changedAtEpochMilliseconds: Long
    ) {
        dataStore.edit {
            putString(LOCAL_PHONE_NUMBER, phoneNumber)
            putString(PHONE_NUMBER_TO_ANNOUNCE, phoneNumber)
            putLong(PHONE_NUMBER_CHANGED_AT, changedAtEpochMilliseconds)
        }
    }

    // Both keys are written in one edit; combining two observations would first emit the new number with the old time.

    /** The changed number contacts were not told yet and when it changed; null when there is none. */
    fun observePhoneNumberToAnnounce(): Flow<Pair<String, Long>?> =
        dataStore.observeString(PHONE_NUMBER_TO_ANNOUNCE).map { phoneNumber ->
            phoneNumber?.let { number -> number to dataStore.getLong(PHONE_NUMBER_CHANGED_AT) }
        }

    /** Forgets the announcement of [phoneNumber], unless the number was changed again meanwhile. */
    suspend fun markPhoneNumberAnnounced(phoneNumber: String) {
        if (dataStore.getString(PHONE_NUMBER_TO_ANNOUNCE) == phoneNumber) {
            dataStore.edit {
                removeString(PHONE_NUMBER_TO_ANNOUNCE)
                removeLong(PHONE_NUMBER_CHANGED_AT)
            }
        }
    }

    suspend fun deletePhoneName() {
        dataStore.edit {
            removeString(LOCAL_PHONE_NUMBER)
            removeString(LOCAL_NAME)
            removeString(PHONE_NUMBER_TO_ANNOUNCE)
            removeLong(PHONE_NUMBER_CHANGED_AT)
        }
    }

    suspend fun getLocalPhoneNumber(): Result<String> =
        safeSuspendCall(logFailure = false) {
            val storedPhoneNumber =
                loadPhoneNumber()
                    ?.takeIf { it.isNotBlank() }
                    ?: error("Local phone number has not been configured")

            phoneNumberNormalizer.normalize(phoneNumber = storedPhoneNumber).getOrThrow()
        }

    private companion object {
        const val PREFIX = "identity.profile."
        const val LOCAL_PHONE_NUMBER = "${PREFIX}phone_number"
        const val LOCAL_NAME = "${PREFIX}name"
        const val PHONE_NUMBER_TO_ANNOUNCE = "${PREFIX}phone_number_to_announce"
        const val PHONE_NUMBER_CHANGED_AT = "${PREFIX}phone_number_changed_at"
    }
}
