package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository
import com.cbgm.sparrow.protocol.mailbox.LocalMailboxCredential
import com.cbgm.sparrow.protocol.mailbox.MailboxDeliveryRoute

/** No mailboxes: every revocation succeeds at once. */
internal object NoMailboxRoutes : MailboxRouteRepository {
    override suspend fun localForContact(contactId: String) = Result.success<LocalMailboxCredential?>(null)

    override suspend fun remoteForRecipientRoutingId(routingId: String) = Result.success<MailboxDeliveryRoute?>(null)

    override suspend fun remoteForContact(contactId: String) = Result.success<MailboxDeliveryRoute?>(null)

    override suspend fun allLocal() = Result.success(emptyList<LocalMailboxCredential>())

    override suspend fun saveLocal(credential: LocalMailboxCredential) = Result.success(Unit)

    override suspend fun saveRemote(contactId: String, route: MailboxDeliveryRoute) = Result.success(Unit)

    override suspend fun markLocalRevocationPending(contactId: String) = Result.success(Unit)

    override suspend fun deleteLocal(contactId: String) = Result.success(Unit)

    override suspend fun deleteRemote(contactId: String) = Result.success(Unit)

    override suspend fun deleteAllRemote() = Result.success(Unit)

    override suspend fun allRetiring() = Result.success(emptyList<LocalMailboxCredential>())

    override suspend fun retireLocal(retiring: LocalMailboxCredential, replacement: LocalMailboxCredential) = Result.success(Unit)

    override suspend fun saveRetiring(credential: LocalMailboxCredential) = Result.success(Unit)

    override suspend fun markRetiringRevocationPending(contactId: String) = Result.success(Unit)

    override suspend fun deleteRetiring(routeId: String) = Result.success(Unit)

    override suspend fun revokeForContact(contactId: String) = Result.success(Unit)

    override suspend fun revokeAll() = Result.success(Unit)

    override suspend fun retryPendingRevocations() = Result.success(0)
}
