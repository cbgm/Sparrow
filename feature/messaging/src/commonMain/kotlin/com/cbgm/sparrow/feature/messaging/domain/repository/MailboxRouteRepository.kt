package com.cbgm.sparrow.feature.messaging.domain.repository

import com.cbgm.sparrow.protocol.mailbox.LocalMailboxCredential
import com.cbgm.sparrow.protocol.mailbox.MailboxDeliveryRoute

/** This device's mailbox credentials for its contacts, and the contacts' mailbox routes. */
interface MailboxRouteRepository {
    suspend fun localForContact(contactId: String): Result<LocalMailboxCredential?>

    suspend fun remoteForRecipientRoutingId(routingId: String): Result<MailboxDeliveryRoute?>

    /**
     * The contact's mailbox route, found by the contact itself: a contact's routing table holds only its phone
     * alias, not the address derived from its key that messages to a verified contact use.
     */
    suspend fun remoteForContact(contactId: String): Result<MailboxDeliveryRoute?>

    suspend fun allLocal(): Result<List<LocalMailboxCredential>>

    suspend fun saveLocal(credential: LocalMailboxCredential): Result<Unit>

    suspend fun saveRemote(
        contactId: String,
        route: MailboxDeliveryRoute
    ): Result<Unit>

    suspend fun markLocalRevocationPending(contactId: String): Result<Unit>

    suspend fun deleteLocal(contactId: String): Result<Unit>

    suspend fun deleteRemote(contactId: String): Result<Unit>

    suspend fun deleteAllRemote(): Result<Unit>

    /**
     * Local credentials replaced by a renewal. They stay readable until they expire, so envelopes still in them and
     * those the contact sends before it learned the new route are not lost.
     */
    suspend fun allRetiring(): Result<List<LocalMailboxCredential>>

    /** Keeps [retiring] as a retiring credential and makes [replacement] the contact's credential, atomically. */
    suspend fun retireLocal(
        retiring: LocalMailboxCredential,
        replacement: LocalMailboxCredential
    ): Result<Unit>

    suspend fun saveRetiring(credential: LocalMailboxCredential): Result<Unit>

    suspend fun markRetiringRevocationPending(contactId: String): Result<Unit>

    suspend fun deleteRetiring(routeId: String): Result<Unit>

    /**
     * Revokes the contact's mailboxes on their node, retiring ones included, and forgets its route. A revocation the
     * node does not take now stays pending and does not fail the call.
     */
    suspend fun revokeForContact(contactId: String): Result<Unit>

    /** Revokes every mailbox and forgets every contact's route; fails when revocations remain pending. */
    suspend fun revokeAll(): Result<Unit>

    /** Tries every pending revocation again; returns how many succeeded. */
    suspend fun retryPendingRevocations(): Result<Int>
}
