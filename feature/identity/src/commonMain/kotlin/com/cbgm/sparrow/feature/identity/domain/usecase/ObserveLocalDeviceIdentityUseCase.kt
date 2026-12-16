package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.model.LocalDeviceIdentity
import com.cbgm.sparrow.feature.identity.domain.repository.IdentityRepository
import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityKeyRepository
import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityProfileRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest

/**
 * The device identity whenever it, its keys or the phone number change; null while there is none or its keys are not
 * usable (before onboarding, after a reset or a lost key store).
 */
class ObserveLocalDeviceIdentityUseCase(
    private val identityRepository: IdentityRepository,
    private val keyRepository: LocalIdentityKeyRepository,
    private val profileRepository: LocalIdentityProfileRepository
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(): Flow<LocalDeviceIdentity?> =
        combine(
            identityRepository.observeIdentity(),
            identityRepository.observeKeysUsable(),
            profileRepository.observePhoneNumber()
        ) { identity, keysUsable, _ -> identity != null && keysUsable }
            .mapLatest { present -> if (present) load() else null }
            .distinctUntilChanged()

    private suspend fun load(): LocalDeviceIdentity? {
        val signingKeyPair = keyRepository.getSigningKeyPair().getOrNull() ?: return null
        val encryptionKeyPair = keyRepository.getEncryptionKeyPair().getOrNull() ?: return null
        return LocalDeviceIdentity(
            signingKeyPair = signingKeyPair,
            encryptionKeyPair = encryptionKeyPair,
            phoneNumber = profileRepository.requirePhoneNumber().getOrNull()
        )
    }
}
