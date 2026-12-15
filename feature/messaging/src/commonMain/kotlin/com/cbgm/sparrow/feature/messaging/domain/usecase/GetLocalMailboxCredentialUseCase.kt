package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository
import com.cbgm.sparrow.protocol.mailbox.LocalMailboxCredential

/** This device's mailbox credential for a contact, or null. */
class GetLocalMailboxCredentialUseCase(
    private val repository: MailboxRouteRepository
) {
    suspend operator fun invoke(contactId: String): Result<LocalMailboxCredential?> =
        repository.localForContact(contactId = contactId)
}
