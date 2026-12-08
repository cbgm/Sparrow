package com.cbgm.sparrow.feature.transport.data.controlplane

import com.cbgm.sparrow.protocol.transport.PhoneAliasOwnerSource

/** The owner from the invitation-route lookup (paid with the proof of work, through the relays). */
internal class PhoneAliasOwnerDataSource(
    private val routes: InvitationRouteRemoteDataSource
) : PhoneAliasOwnerSource {
    override suspend fun findOwner(aliasRoutingId: String): Result<String?> =
        routes.find(aliasRoutingId).map { route -> route?.ownerRoutingId }
}
