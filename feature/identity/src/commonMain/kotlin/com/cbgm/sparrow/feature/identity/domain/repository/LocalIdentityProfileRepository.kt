package com.cbgm.sparrow.feature.identity.domain.repository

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

    suspend fun deletePhoneName(): Result<Unit>
}
