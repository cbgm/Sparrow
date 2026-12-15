package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.messaging.data.mailbox.MailboxRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.mailbox.MailboxRouteLocalDataSource
import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository
import com.cbgm.sparrow.protocol.mailbox.LocalMailboxCredential
import com.cbgm.sparrow.protocol.mailbox.MailboxDeliveryRoute

/**
 * Mailbox routes and the revocation of mailbox capabilities on their node. Once a revocation is marked pending it is
 * never lost: a node that is unreachable or refuses is retried by the provisioning, and the caller (deleting a chat,
 * approving an identity change) is not blocked by it. Revoking a contact also revokes its retiring mailboxes, the ones a
 * renewal replaced.
 */
internal class MailboxRouteRepositoryImpl(
    private val dataSource: MailboxRouteLocalDataSource,
    private val mailboxDataSource: MailboxRemoteDataSource
) : MailboxRouteRepository {
    private val logger = SparrowLog.withTag("MailboxRouteRepository")

    override suspend fun localForContact(contactId: String): Result<LocalMailboxCredential?> = dataSource.localForContact(contactId)

    override suspend fun remoteForRecipientRoutingId(routingId: String): Result<MailboxDeliveryRoute?> = dataSource.remoteForRecipientRoutingId(routingId)

    override suspend fun remoteForContact(contactId: String): Result<MailboxDeliveryRoute?> = dataSource.remoteForContact(contactId)

    override suspend fun allLocal(): Result<List<LocalMailboxCredential>> = dataSource.allLocal()

    override suspend fun saveLocal(credential: LocalMailboxCredential): Result<Unit> = dataSource.saveLocal(credential)

    override suspend fun saveRemote(contactId: String, route: MailboxDeliveryRoute): Result<Unit> = dataSource.saveRemote(contactId, route)

    override suspend fun markLocalRevocationPending(contactId: String): Result<Unit> = dataSource.markLocalRevocationPending(contactId)

    override suspend fun deleteLocal(contactId: String): Result<Unit> = dataSource.deleteLocal(contactId)

    override suspend fun deleteRemote(contactId: String): Result<Unit> = dataSource.deleteRemote(contactId)

    override suspend fun deleteAllRemote(): Result<Unit> = dataSource.deleteAllRemote()

    override suspend fun allRetiring(): Result<List<LocalMailboxCredential>> = dataSource.allRetiring()

    override suspend fun retireLocal(retiring: LocalMailboxCredential, replacement: LocalMailboxCredential): Result<Unit> = dataSource.retireLocal(retiring, replacement)

    override suspend fun saveRetiring(credential: LocalMailboxCredential): Result<Unit> = dataSource.saveRetiring(credential)

    override suspend fun markRetiringRevocationPending(contactId: String): Result<Unit> = dataSource.markRetiringRevocationPending(contactId)

    override suspend fun deleteRetiring(routeId: String): Result<Unit> = dataSource.deleteRetiring(routeId)

    override suspend fun revokeForContact(contactId: String): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            require(contactId.isNotBlank()) { "Contact ID must not be blank" }
            dataSource.deleteRemote(contactId).getOrThrow()
            val retiring = dataSource.allRetiring().getOrThrow().filter { credential -> credential.contactId == contactId }
            if (retiring.isNotEmpty()) dataSource.markRetiringRevocationPending(contactId).getOrThrow()
            retiring.forEach { credential ->
                revokeAndDeleteRetiring(credential).onFailure { failure ->
                    logger.warn(failure) { "Retiring mailbox revocation for $contactId stays pending" }
                }
            }
            val credential = dataSource.localForContact(contactId).getOrThrow() ?: return@safeSuspendCall
            dataSource.markLocalRevocationPending(contactId).getOrThrow()
            revokeAndDelete(credential).onFailure { failure ->
                logger.warn(failure) { "Mailbox revocation for $contactId stays pending" }
            }
        }

    override suspend fun revokeAll(): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            dataSource.deleteAllRemote().getOrThrow()
            val retiringFailures =
                dataSource.allRetiring().getOrThrow().mapNotNull { credential ->
                    dataSource.markRetiringRevocationPending(credential.contactId).getOrThrow()
                    revokeAndDeleteRetiring(credential).exceptionOrNull()
                }
            val failures =
                retiringFailures +
                    dataSource.allLocal().getOrThrow().mapNotNull { credential ->
                        dataSource.markLocalRevocationPending(credential.contactId).getOrThrow()
                        revokeAndDelete(credential).exceptionOrNull()
                    }
            if (failures.isNotEmpty()) {
                throw IllegalStateException(
                    "${failures.size} mailbox capability revocation(s) remain pending",
                    failures.first()
                )
            }
        }

    /** Every pending revocation is tried; one that fails stays pending without holding up the others. */
    override suspend fun retryPendingRevocations(): Result<Int> =
        safeSuspendCall(logFailure = false) {
            val retiring =
                dataSource
                    .allRetiring()
                    .getOrThrow()
                    .filter(LocalMailboxCredential::revocationPending)
                    .count { credential -> logPending(credential, revokeAndDeleteRetiring(credential)) }
            retiring +
                dataSource
                    .allLocal()
                    .getOrThrow()
                    .filter(LocalMailboxCredential::revocationPending)
                    .count { credential -> logPending(credential, revokeAndDelete(credential)) }
        }

    private fun logPending(credential: LocalMailboxCredential, revocation: Result<Unit>): Boolean =
        revocation
            .onFailure { failure ->
                logger.warn(failure) { "Mailbox revocation for ${credential.contactId} stays pending" }
            }.isSuccess

    private suspend fun revokeAndDelete(credential: LocalMailboxCredential): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            mailboxDataSource.revoke(credential).getOrThrow()
            dataSource.deleteLocal(credential.contactId).getOrThrow()
        }

    private suspend fun revokeAndDeleteRetiring(credential: LocalMailboxCredential): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            mailboxDataSource.revoke(credential).getOrThrow()
            dataSource.deleteRetiring(credential.deliveryRoute.routeId).getOrThrow()
        }
}
