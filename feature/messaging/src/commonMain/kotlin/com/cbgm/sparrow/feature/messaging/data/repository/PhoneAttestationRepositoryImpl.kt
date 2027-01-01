package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.messaging.data.controlplane.PhoneAttestationRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.controlplane.PhoneAttestationStateDataSource
import com.cbgm.sparrow.feature.messaging.data.controlplane.PhoneVerificationSlot
import com.cbgm.sparrow.feature.messaging.domain.model.PhoneVerificationSlotStatus
import com.cbgm.sparrow.feature.messaging.domain.repository.PhoneAttestationRepository
import kotlinx.coroutines.flow.Flow

internal class PhoneAttestationRepositoryImpl(
    private val remoteDataSource: PhoneAttestationRemoteDataSource,
    private val stateDataSource: PhoneAttestationStateDataSource
) : PhoneAttestationRepository {
    override suspend fun keepToken(token: String) = stateDataSource.keepToken(token)

    override suspend fun awaitTokenUsed(): Result<Unit> =
        safeSuspendCall(logFailure = false) { stateDataSource.awaitTokenUsed() }

    override suspend fun reserveSlot(): Result<PhoneVerificationSlotStatus> =
        safeSuspendCall {
            when (val slot = remoteDataSource.reserve()) {
                is PhoneVerificationSlot.Reserved -> {
                    stateDataSource.keepSlot(slot.slot, slot.expiresAtEpochMilliseconds)
                    PhoneVerificationSlotStatus.Reserved(resends = slot.resends)
                }
                is PhoneVerificationSlot.DayFull -> PhoneVerificationSlotStatus.DayFull(slot.retryAtEpochMilliseconds)
                // Without a verifier the number stays unverified anyway; the usual single resend applies.
                PhoneVerificationSlot.NotOffered -> PhoneVerificationSlotStatus.Reserved(resends = DEFAULT_RESENDS)
            }
        }

    override fun observeLimitReached(): Flow<Boolean> = stateDataSource.observeLimitReached()

    private companion object {
        const val DEFAULT_RESENDS = 1
    }
}
