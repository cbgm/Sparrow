package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.feature.messaging.data.datasource.LocalTransportIdentityDataSource
import com.cbgm.sparrow.feature.messaging.domain.model.LocalTransportIdentity
import com.cbgm.sparrow.feature.messaging.domain.repository.LocalTransportIdentityRepository

internal class LocalTransportIdentityRepositoryImpl(
    private val dataSource: LocalTransportIdentityDataSource
) : LocalTransportIdentityRepository {
    override fun set(identity: LocalTransportIdentity?) = dataSource.set(identity)
}
