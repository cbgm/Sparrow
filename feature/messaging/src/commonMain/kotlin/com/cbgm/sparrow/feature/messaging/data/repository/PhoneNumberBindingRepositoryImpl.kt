package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.feature.messaging.data.controlplane.AliasClaimRegistrar
import com.cbgm.sparrow.feature.messaging.domain.model.PhoneNumberBindingStatus
import com.cbgm.sparrow.feature.messaging.domain.repository.PhoneNumberBindingRepository
import kotlinx.coroutines.flow.Flow

internal class PhoneNumberBindingRepositoryImpl(
    private val aliasClaims: AliasClaimRegistrar
) : PhoneNumberBindingRepository {
    override fun observe(): Flow<PhoneNumberBindingStatus> = aliasClaims.binding

    override fun requestClaim() = aliasClaims.requestClaim()
}
