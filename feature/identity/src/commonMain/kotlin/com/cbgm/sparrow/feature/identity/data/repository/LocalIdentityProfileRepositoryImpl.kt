package com.cbgm.sparrow.feature.identity.data.repository

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.identity.data.datasource.LocalIdentityProfileDataSource
import com.cbgm.sparrow.feature.identity.domain.model.PhoneNumberAnnouncement
import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class LocalIdentityProfileRepositoryImpl(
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

    override suspend fun changePhoneNumber(phoneNumber: String): Result<Unit> =
        safeSuspendCall {
            require(phoneNumber.isNotBlank()) { "Phone number must not be blank" }
            dataSource.changePhoneNumber(phoneNumber, SystemClock.nowEpochMilliseconds())
        }

    override fun observePhoneNumberToAnnounce(): Flow<PhoneNumberAnnouncement?> =
        dataSource.observePhoneNumberToAnnounce().map { announcement ->
            announcement?.let { (phoneNumber, changedAt) -> PhoneNumberAnnouncement(phoneNumber, changedAt) }
        }

    override suspend fun markPhoneNumberAnnounced(phoneNumber: String): Result<Unit> =
        safeSuspendCall { dataSource.markPhoneNumberAnnounced(phoneNumber) }

    override suspend fun deletePhoneName(): Result<Unit> =
        safeSuspendCall { dataSource.deletePhoneName() }
}
