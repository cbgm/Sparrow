package com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.mailbox

import com.cbgm.sparrow.core.crypto.signature.DetachedSignatureCrypto
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.contacts.domain.usecase.GetMailboxRouteSigningPublicKeyUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.DeleteContactMailboxRouteUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.GetContactMailboxRouteUseCase
import com.cbgm.sparrow.feature.messaging.runtime.mailbox.MailboxRoutePayloadEncoder

/**
 * A contact who installed Sparrow anew no longer reads the mailbox its old installation gave us. Once the user accepted
 * the new keys, the stored route is no longer signed with the contact's key; it is forgotten before a packet is sent,
 * so the packet goes into the invitation mailbox of the new installation until it sends its own route. Without this,
 * everything sent between the acceptance and the new route (for example the first group message) would be lost.
 */
class StaleMailboxRouteFilter(
    private val getRouteSigningPublicKey: GetMailboxRouteSigningPublicKeyUseCase,
    private val deleteContactMailboxRoute: DeleteContactMailboxRouteUseCase,
    private val getContactMailboxRoute: GetContactMailboxRouteUseCase,
    private val signatureCrypto: DetachedSignatureCrypto,
    private val payloadEncoder: MailboxRoutePayloadEncoder
) {
    private val logger = SparrowLog.withTag("StaleMailboxRouteFilter")

    suspend fun forgetStaleRoute(contactId: String) {
        val route = getContactMailboxRoute(contactId).getOrNull() ?: return
        // Without a key (handshake not complete) the route is kept: nothing proves it stale.
        val signingPublicKey = getRouteSigningPublicKey(contactId).getOrNull() ?: return
        val signedByContact =
            signatureCrypto
                .verify(
                    payload = payloadEncoder.encode(route.copy(identitySignature = byteArrayOf())),
                    signingPublicKey = signingPublicKey,
                    signature = route.identitySignature
                ).isSuccess
        if (signedByContact) return
        deleteContactMailboxRoute(contactId)
            .onSuccess { logger.info { "Mailbox route of contact $contactId came from its former installation; forgotten" } }
    }
}
