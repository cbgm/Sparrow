package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.feature.messaging.data.controlplane.InvitationRouteRemoteDataSource
import com.cbgm.sparrow.feature.messaging.domain.repository.PhoneAliasOwnerRepository

/** The owner from the invitation-route lookup (paid with the proof of work, through the relays). */
internal class PhoneAliasOwnerRepositoryImpl(
    private val routes: InvitationRouteRemoteDataSource
) : PhoneAliasOwnerRepository {
    override suspend fun findOwner(aliasRoutingId: String): Result<String?> =
        routes.find(aliasRoutingId).map { route -> route?.ownerRoutingId }
}
