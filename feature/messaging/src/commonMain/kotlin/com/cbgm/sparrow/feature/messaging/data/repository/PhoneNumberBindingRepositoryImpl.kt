package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.feature.messaging.data.datasource.AliasClaimRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.LocalTransportIdentityDataSource
import com.cbgm.sparrow.feature.messaging.domain.model.PhoneNumberBindingStatus
import com.cbgm.sparrow.feature.messaging.domain.repository.PhoneNumberBindingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

internal class PhoneNumberBindingRepositoryImpl(
    private val aliasClaimRemoteDataSource: AliasClaimRemoteDataSource,
    private val localIdentity: LocalTransportIdentityDataSource
) : PhoneNumberBindingRepository {
    override fun observe(): Flow<PhoneNumberBindingStatus> = aliasClaimRemoteDataSource.binding

    override suspend fun requestClaim(phoneNumber: String) {
        withTimeoutOrNull(NUMBER_HANDOVER_TIMEOUT_MILLISECONDS.milliseconds) { localIdentity.awaitPhoneNumber(phoneNumber) }
        aliasClaimRemoteDataSource.requestClaim()
    }

    private companion object {
        const val NUMBER_HANDOVER_TIMEOUT_MILLISECONDS = 10_000L
    }
}
