package com.cbgm.sparrow.feature.identity.domain.repository

import com.cbgm.sparrow.feature.identity.domain.model.PhoneNumberAnnouncement
import kotlinx.coroutines.flow.Flow

interface LocalIdentityProfileRepository {
    fun observePhoneNumber(): Flow<String?>

    suspend fun loadPhoneName(): Result<Pair<String, String>?>

    suspend fun savePhoneName(
        phoneNumber: String,
        name: String
    ): Result<Unit>

    suspend fun loadPhoneNumber(): Result<String?>

    /** The configured phone number, normalized; fails when none is configured yet. */
    suspend fun requirePhoneNumber(): Result<String>

    /** Replaces the verified number; contacts are told about it ([observePhoneNumberToAnnounce]). */
    suspend fun changePhoneNumber(phoneNumber: String): Result<Unit>

    /** The changed number contacts were not told yet; null when there is none. */
    fun observePhoneNumberToAnnounce(): Flow<PhoneNumberAnnouncement?>

    suspend fun markPhoneNumberAnnounced(phoneNumber: String): Result<Unit>

    suspend fun deletePhoneName(): Result<Unit>
}
