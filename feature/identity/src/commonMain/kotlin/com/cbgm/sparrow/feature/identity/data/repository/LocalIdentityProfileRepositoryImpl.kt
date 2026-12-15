package com.cbgm.sparrow.feature.identity.data.repository

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.identity.data.datasource.LocalIdentityProfileDataSource
import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityProfileRepository
import kotlinx.coroutines.flow.Flow

class LocalIdentityProfileRepositoryImpl(
    private val dataSource: LocalIdentityProfileDataSource
) : LocalIdentityProfileRepository {
    override fun observePhoneNumber(): Flow<String?> = dataSource.observePhoneNumber()

    override suspend fun loadPhoneName(): Result<Pair<String, String>?> =
        safeSuspendCall { dataSource.loadPhoneName() }

    override suspend fun requirePhoneNumber(): Result<String> = dataSource.getLocalPhoneNumber()

    override suspend fun loadPhoneNumber(): Result<String?> =
        safeSuspendCall { dataSource.loadPhoneNumber() }

    override suspend fun savePhoneName(
        phoneNumber: String,
        name: String
    ): Result<Unit> =
        safeSuspendCall {
            require(phoneNumber.isNotBlank()) { "Phone number must not be blank" }
            dataSource.savePhoneName(phoneNumber = phoneNumber, name = name)
        }

    override fun keepPhoneVerificationToken(token: String) =
        dataSource.keepPhoneVerificationToken(token)

    override fun observePhoneVerificationLimitReached(): Flow<Boolean> =
        dataSource.observePhoneVerificationLimitReached()

    override suspend fun deletePhoneName(): Result<Unit> =
        safeSuspendCall { dataSource.deletePhoneName() }
}
