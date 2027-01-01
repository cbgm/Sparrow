package com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.mailbox

import com.cbgm.sparrow.core.crypto.signature.DetachedSignatureCrypto
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalSigningKeyPairUseCase
import com.cbgm.sparrow.feature.messaging.domain.model.LocalMailboxCredential
import com.cbgm.sparrow.feature.messaging.domain.usecase.CreateMailboxUseCase
import com.cbgm.sparrow.feature.messaging.runtime.mailbox.MailboxRoutePayloadEncoder

class MailboxCredentialFactory(
    private val createMailbox: CreateMailboxUseCase,
    private val getLocalSigningKeyPair: GetLocalSigningKeyPairUseCase,
    private val signatureCrypto: DetachedSignatureCrypto,
    private val payloadEncoder: MailboxRoutePayloadEncoder
) {
    suspend fun create(
        contactId: String,
        nodeId: String,
        routeEndpoint: String,
        accessEndpoint: String,
        sequence: Long,
        expiresAtEpochMilliseconds: Long
    ): LocalMailboxCredential {
        val created =
            createMailbox(
                contactId = contactId,
                nodeId = nodeId,
                routeEndpoint = routeEndpoint,
                accessEndpoint = accessEndpoint,
                sequence = sequence,
                expiresAtEpochMilliseconds = expiresAtEpochMilliseconds
            ).getOrThrow()
        val keyPair = getLocalSigningKeyPair().getOrThrow()
        val unsignedRoute = created.deliveryRoute.copy(identitySignature = byteArrayOf())
        val signature =
            signatureCrypto
                .sign(payloadEncoder.encode(unsignedRoute), keyPair.privateKey)
                .getOrThrow()
        return created.copy(
            deliveryRoute = unsignedRoute.copy(identitySignature = signature)
        )
    }
}
