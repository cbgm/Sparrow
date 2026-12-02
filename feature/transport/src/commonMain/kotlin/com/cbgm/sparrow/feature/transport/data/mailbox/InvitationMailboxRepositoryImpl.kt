package com.cbgm.sparrow.feature.transport.data.mailbox

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.transport.data.directory.NodeEndpointRemoteDataSource
import com.cbgm.sparrow.feature.transport.data.mailbox.InvitationMailboxRepositoryImpl.Companion.LIFETIME_MILLISECONDS
import com.cbgm.sparrow.feature.transport.data.routing.RoutingIdLocalDataSource
import com.cbgm.sparrow.feature.transport.domain.model.NodeEndpoint
import com.cbgm.sparrow.feature.transport.domain.repository.InvitationMailboxRepository
import com.cbgm.sparrow.protocol.mailbox.LocalMailboxCredential
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Keeps this device's invitation mailbox: the one anyone without a mailbox route of this device puts packets into (a
 * first invitation, or the answers before the device's own route arrived). It lives [LIFETIME_MILLISECONDS]; a week
 * before it expires, or when its node left the signed directory or moved, a new one is opened on the first mailbox
 * node, and the alias claims name the new one from then on. The old one stays readable until it expired; the node
 * deletes it then. One on a node that left the signed directory (another network, or a removed node) is no longer
 * read: nobody reaches it any more, and waiting there only fails; one on a node that moved is read at its new address.
 */
internal class InvitationMailboxRepositoryImpl(
    private val nodeEndpointDataSource: NodeEndpointRemoteDataSource,
    private val routingIdDataSource: RoutingIdLocalDataSource,
    private val mailboxDataSource: MailboxRemoteDataSource,
    private val store: InvitationMailboxStore,
    private val now: () -> Long = SystemClock::nowEpochMilliseconds
) : InvitationMailboxRepository {
    private val renewing = Mutex()

    override suspend fun current(): Result<LocalMailboxCredential> =
        safeSuspendCall(logFailure = false) {
            renewing.withLock {
                val at = now()
                val stored = store.all()
                val live = stored.filter { mailbox -> mailbox.deliveryRoute.expiresAtEpochMilliseconds > at }
                // Without a fresh directory (offline) a mailbox that does not expire soon is kept as it is.
                val nodes = mailboxNodes()
                val current = live.firstOrNull()?.takeIf { mailbox -> mailbox.staysUsable(at, nodes.getOrNull()) }
                if (current != null) {
                    if (live != stored) store.replace(live)
                    return@withLock current
                }
                val node = nodes.getOrThrow().first()
                val opened =
                    mailboxDataSource
                        .createInvitation(
                            nodeId = node.nodeId,
                            routeEndpoint = checkNotNull(node.mailboxRouteEndpoint),
                            accessEndpoint = checkNotNull(node.mailboxAccessEndpoint),
                            expiresAtEpochMilliseconds = at + LIFETIME_MILLISECONDS
                        ).getOrThrow()
                store.replace(listOf(opened) + live)
                opened
            }
        }

    override suspend fun receiving(): Result<List<LocalMailboxCredential>> =
        safeSuspendCall(logFailure = false) {
            val at = now()
            val live = store.all().filter { mailbox -> mailbox.deliveryRoute.expiresAtEpochMilliseconds > at }
            // Without a cached directory (offline, first start) every live mailbox is kept.
            val nodes =
                nodeEndpointDataSource
                    .resolveCached(routingIdDataSource.getLocalRoutingId().getOrThrow())
                    .getOrNull()
                    ?: return@safeSuspendCall live
            live.mapNotNull { mailbox ->
                nodes
                    .firstOrNull { node -> node.nodeId == mailbox.deliveryRoute.nodeId }
                    ?.let { node -> node.mailboxAccessEndpoint?.let { endpoint -> mailbox.copy(accessEndpoint = endpoint) } ?: mailbox }
            }
        }

    /** [nodes] null: the directory could not be fetched, so only the expiry decides. */
    private fun LocalMailboxCredential.staysUsable(
        at: Long,
        nodes: List<NodeEndpoint>?
    ): Boolean =
        deliveryRoute.expiresAtEpochMilliseconds > at + RENEWAL_WINDOW_MILLISECONDS &&
            (
                nodes == null ||
                    nodes.any { node ->
                        node.nodeId == deliveryRoute.nodeId &&
                            node.mailboxRouteEndpoint == deliveryRoute.nodeEndpoint &&
                            node.mailboxAccessEndpoint == accessEndpoint
                    }
            )

    private suspend fun mailboxNodes(): Result<List<NodeEndpoint>> =
        safeSuspendCall(logFailure = false) {
            nodeEndpointDataSource
                .resolve(routingIdDataSource.getLocalRoutingId().getOrThrow())
                .getOrThrow()
                .filter { node -> node.mailboxRouteEndpoint != null && node.mailboxAccessEndpoint != null }
                .also { nodes -> check(nodes.isNotEmpty()) { "No mailbox-capable node is available" } }
        }

    companion object {
        private const val LIFETIME_MILLISECONDS = 30L * 24L * 60L * 60L * 1_000L
        private const val RENEWAL_WINDOW_MILLISECONDS = 7L * 24L * 60L * 60L * 1_000L
    }
}
