package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.model.Contact
import com.cbgm.sparrow.feature.contacts.domain.model.withRemoteIdentity
import com.cbgm.sparrow.feature.contacts.domain.repository.ContactRepository
import com.cbgm.sparrow.feature.identity.domain.model.KeyExchangeStatus
import com.cbgm.sparrow.feature.identity.domain.usecase.ObserveRemoteIdentitiesUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Composes owner-provided read streams without leaking Identity's DAO into Contacts. */
class ObserveContactsUseCase(
    private val repository: ContactRepository,
    private val observeRemoteIdentities: ObserveRemoteIdentitiesUseCase
) {
    operator fun invoke(): Flow<List<Contact>> =
        combine(repository.observeContacts(), observeRemoteIdentities()) { contacts, identities ->
            val identitiesByPeerId = identities.associateBy { identity -> identity.peerId }
            contacts.map { contact -> contact.withRemoteIdentity(identitiesByPeerId[contact.id]) }
        }.distinctUntilChanged()

    /**
     * The contacts a list shows. A sender known only by its phone alias (an invitation that was not accepted yet) is
     * stored as a nameless contact; it is not a contact of the user, so lists leave it out until it has a name, a phone
     * book entry or a completed key exchange.
     */
    fun listed(): Flow<List<Contact>> = invoke().map { contacts -> contacts.filter(Contact::isListed) }
}

private fun Contact.isListed(): Boolean =
    !displayName.isNullOrBlank() ||
        deviceContactId != null ||
        sparrowIdentity?.keyExchangeStatus == KeyExchangeStatus.MUTUAL
