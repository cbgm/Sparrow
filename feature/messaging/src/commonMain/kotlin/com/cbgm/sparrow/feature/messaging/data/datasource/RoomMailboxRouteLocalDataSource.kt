package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.data.database.dao.MailboxRouteDao
import com.cbgm.sparrow.data.database.entity.LocalMailboxCredentialEntity
import com.cbgm.sparrow.data.database.entity.RemoteMailboxRouteEntity
import com.cbgm.sparrow.data.database.entity.RetiringMailboxCredentialEntity
import com.cbgm.sparrow.feature.messaging.data.dto.toMailboxDeliveryRoute
import com.cbgm.sparrow.feature.messaging.domain.model.LocalMailboxCredential
import com.cbgm.sparrow.feature.messaging.domain.model.MailboxDeliveryRoute

internal class RoomMailboxRouteLocalDataSource(
    private val dao: MailboxRouteDao
) : MailboxRouteLocalDataSource {
    override suspend fun localForContact(contactId: String): Result<LocalMailboxCredential?> = safeSuspendCall(logFailure = false) { dao.findLocal(contactId)?.toLocalMailboxCredential() }

    override suspend fun remoteForRecipientRoutingId(routingId: String): Result<MailboxDeliveryRoute?> = safeSuspendCall(logFailure = false) { dao.findRemoteByRoutingId(routingId)?.toMailboxDeliveryRoute() }

    override suspend fun remoteForContact(contactId: String): Result<MailboxDeliveryRoute?> = safeSuspendCall(logFailure = false) { dao.findRemote(contactId)?.toMailboxDeliveryRoute() }

    override suspend fun allLocal(): Result<List<LocalMailboxCredential>> = safeSuspendCall(logFailure = false) { dao.allLocal().map(LocalMailboxCredentialEntity::toLocalMailboxCredential) }

    override suspend fun saveLocal(credential: LocalMailboxCredential): Result<Unit> = safeSuspendCall(logFailure = false) { dao.upsertLocal(credential.toLocalMailboxCredentialEntity()) }

    override suspend fun saveRemote(
        contactId: String,
        route: MailboxDeliveryRoute
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val current = dao.findRemote(contactId)
            if (current == null || route.sequence > current.sequence ||
                (route.sequence == current.sequence && route.routeId == current.routeId)
            ) {
                dao.upsertRemote(route.toRemoteMailboxRouteEntity(contactId))
            }
        }

    override suspend fun markLocalRevocationPending(contactId: String): Result<Unit> = safeSuspendCall(logFailure = false) { dao.markLocalRevocationPending(contactId) }

    override suspend fun deleteLocal(contactId: String): Result<Unit> = safeSuspendCall(logFailure = false) { dao.deleteLocal(contactId) }

    override suspend fun deleteRemote(contactId: String): Result<Unit> = safeSuspendCall(logFailure = false) { dao.deleteRemote(contactId) }

    override suspend fun deleteAllRemote(): Result<Unit> = safeSuspendCall(logFailure = false) { dao.deleteAllRemote() }

    override suspend fun allRetiring(): Result<List<LocalMailboxCredential>> =
        safeSuspendCall(logFailure = false) { dao.allRetiring().map(RetiringMailboxCredentialEntity::toLocalMailboxCredential) }

    override suspend fun retireLocal(
        retiring: LocalMailboxCredential,
        replacement: LocalMailboxCredential
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            dao.retireLocal(retiring.toRetiringMailboxCredentialEntity(), replacement.toLocalMailboxCredentialEntity())
        }

    override suspend fun saveRetiring(credential: LocalMailboxCredential): Result<Unit> =
        safeSuspendCall(logFailure = false) { dao.upsertRetiring(credential.toRetiringMailboxCredentialEntity()) }

    override suspend fun markRetiringRevocationPending(contactId: String): Result<Unit> =
        safeSuspendCall(logFailure = false) { dao.markRetiringRevocationPending(contactId) }

    override suspend fun deleteRetiring(routeId: String): Result<Unit> = safeSuspendCall(logFailure = false) { dao.deleteRetiring(routeId) }
}

private fun RetiringMailboxCredentialEntity.toLocalMailboxCredential() =
    LocalMailboxCredential(
        contactId,
        MailboxDeliveryRoute(
            routeId,
            nodeId,
            nodeEndpoint,
            mailboxId,
            sendCapability,
            sequence,
            expiresAtEpochMilliseconds,
            identitySignature
        ),
        accessEndpoint,
        retrievalCapability,
        revocationPending
    )

private fun LocalMailboxCredential.toRetiringMailboxCredentialEntity() =
    RetiringMailboxCredentialEntity(
        deliveryRoute.routeId,
        contactId,
        deliveryRoute.nodeId,
        deliveryRoute.nodeEndpoint,
        deliveryRoute.mailboxId,
        deliveryRoute.sendCapability,
        accessEndpoint,
        retrievalCapability,
        deliveryRoute.sequence,
        deliveryRoute.expiresAtEpochMilliseconds,
        deliveryRoute.identitySignature,
        revocationPending
    )

private fun LocalMailboxCredentialEntity.toLocalMailboxCredential() =
    LocalMailboxCredential(
        contactId,
        toMailboxDeliveryRoute(),
        accessEndpoint,
        retrievalCapability,
        revocationPending
    )

private fun LocalMailboxCredentialEntity.toMailboxDeliveryRoute() =
    MailboxDeliveryRoute(
        routeId,
        nodeId,
        nodeEndpoint,
        mailboxId,
        sendCapability,
        sequence,
        expiresAtEpochMilliseconds,
        identitySignature
    )

private fun RemoteMailboxRouteEntity.toMailboxDeliveryRoute() =
    MailboxDeliveryRoute(
        routeId,
        nodeId,
        nodeEndpoint,
        mailboxId,
        sendCapability,
        sequence,
        expiresAtEpochMilliseconds,
        identitySignature
    )

private fun LocalMailboxCredential.toLocalMailboxCredentialEntity() =
    LocalMailboxCredentialEntity(
        contactId,
        deliveryRoute.routeId,
        deliveryRoute.nodeId,
        deliveryRoute.nodeEndpoint,
        deliveryRoute.mailboxId,
        deliveryRoute.sendCapability,
        accessEndpoint,
        retrievalCapability,
        deliveryRoute.sequence,
        deliveryRoute.expiresAtEpochMilliseconds,
        deliveryRoute.identitySignature,
        revocationPending
    )

private fun MailboxDeliveryRoute.toRemoteMailboxRouteEntity(contactId: String) =
    RemoteMailboxRouteEntity(
        contactId,
        routeId,
        nodeId,
        nodeEndpoint,
        mailboxId,
        sendCapability,
        sequence,
        expiresAtEpochMilliseconds,
        identitySignature
    )
