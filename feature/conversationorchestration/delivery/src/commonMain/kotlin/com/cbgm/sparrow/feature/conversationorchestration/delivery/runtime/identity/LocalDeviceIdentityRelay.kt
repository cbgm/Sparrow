package com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.identity

import com.cbgm.sparrow.feature.identity.domain.model.LocalDeviceIdentity
import com.cbgm.sparrow.feature.identity.domain.usecase.ObserveLocalDeviceIdentityUseCase
import com.cbgm.sparrow.feature.messaging.domain.model.LocalTransportIdentity
import com.cbgm.sparrow.feature.messaging.domain.usecase.SetLocalTransportIdentityUseCase

/**
 * Hands the device identity to the network: messaging never reads identity data itself. Runs for the whole process and
 * hands over every change (identity created, restored or reset, keys lost, phone number changed).
 */
class LocalDeviceIdentityRelay(
    private val observeLocalDeviceIdentity: ObserveLocalDeviceIdentityUseCase,
    private val setLocalTransportIdentity: SetLocalTransportIdentityUseCase
) {
    suspend fun run() {
        observeLocalDeviceIdentity().collect { identity -> setLocalTransportIdentity(identity?.toTransportIdentity()) }
    }

    private fun LocalDeviceIdentity.toTransportIdentity(): LocalTransportIdentity =
        LocalTransportIdentity(
            signingKeyPair = signingKeyPair,
            encryptionKeyPair = encryptionKeyPair,
            phoneNumber = phoneNumber
        )
}
