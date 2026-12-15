package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.model.LocalTransportIdentity
import com.cbgm.sparrow.feature.messaging.domain.repository.LocalTransportIdentityRepository

/** Hands the device identity to the network; called whenever the identity or the phone number changes. */
class SetLocalTransportIdentityUseCase(
    private val repository: LocalTransportIdentityRepository
) {
    operator fun invoke(identity: LocalTransportIdentity?) = repository.set(identity)
}
