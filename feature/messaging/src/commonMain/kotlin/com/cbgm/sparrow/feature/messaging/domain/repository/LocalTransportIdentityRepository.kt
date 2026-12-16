package com.cbgm.sparrow.feature.messaging.domain.repository

import com.cbgm.sparrow.feature.messaging.domain.model.LocalTransportIdentity

interface LocalTransportIdentityRepository {
    /** Null while the device has no identity (before onboarding, after a reset). */
    fun set(identity: LocalTransportIdentity?)
}
