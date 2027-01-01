package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.data.datastore.SparrowDataStore
import com.cbgm.sparrow.feature.messaging.data.dto.MailboxDeliveryRouteDto
import com.cbgm.sparrow.feature.messaging.domain.model.InvitationMailbox
import com.cbgm.sparrow.feature.messaging.domain.model.LocalMailboxCredential
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** This device's invitation mailboxes: the current one first, then those a renewal replaced, until they expired. */
internal interface InvitationMailboxStore {
    suspend fun all(): List<LocalMailboxCredential>

    suspend fun replace(mailboxes: List<LocalMailboxCredential>)
}

internal class DataStoreInvitationMailboxStore(
    private val dataStore: SparrowDataStore,
    private val json: Json
) : InvitationMailboxStore {
    override suspend fun all(): List<LocalMailboxCredential> =
        dataStore
            .getString(KEY)
            ?.let { encoded -> safeSuspendCall(logFailure = false) { json.decodeFromString<List<StoredInvitationMailbox>>(encoded) }.getOrNull() }
            .orEmpty()
            .map(StoredInvitationMailbox::credential)

    override suspend fun replace(mailboxes: List<LocalMailboxCredential>) {
        val encoded = json.encodeToString(mailboxes.map(::StoredInvitationMailbox))
        dataStore.edit { putString(KEY, encoded) }
    }

    @Serializable
    private class StoredInvitationMailbox(
        val deliveryRoute: MailboxDeliveryRouteDto,
        val accessEndpoint: String,
        val retrievalCapability: String
    ) {
        constructor(credential: LocalMailboxCredential) : this(
            credential.deliveryRoute.toMailboxDeliveryRouteDto(),
            credential.accessEndpoint,
            credential.retrievalCapability
        )

        fun credential(): LocalMailboxCredential =
            LocalMailboxCredential(
                contactId = InvitationMailbox.CONTACT_ID,
                deliveryRoute = deliveryRoute.toMailboxDeliveryRoute(),
                accessEndpoint = accessEndpoint,
                retrievalCapability = retrievalCapability
            )
    }

    private companion object {
        const val KEY = "transport.invitation_mailboxes"
    }
}
