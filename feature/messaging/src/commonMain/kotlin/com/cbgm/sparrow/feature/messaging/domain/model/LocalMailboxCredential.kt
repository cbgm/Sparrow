package com.cbgm.sparrow.feature.messaging.domain.model

data class LocalMailboxCredential(
    val contactId: String,
    val deliveryRoute: MailboxDeliveryRoute,
    val accessEndpoint: String,
    val retrievalCapability: String,
    val revocationPending: Boolean = false
)
