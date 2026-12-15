package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall

/**
 * Links a contact to the phone book entry the user just created for it: reads the phone book again, finds the new
 * entry by the contact's number and moves it onto the contact, so the phone book name shows everywhere right away.
 */
class LinkAddedPhoneBookContactUseCase(
    private val importDeviceContacts: ImportDeviceContactsUseCase,
    private val inspectContactPeer: InspectContactPeerUseCase,
    private val linkPhoneContact: LinkPhoneContactUseCase
) {
    suspend operator fun invoke(
        contactId: String,
        phoneNumber: String
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            importDeviceContacts().getOrThrow()
            // Without a number to look for, the sync alone is all that can be done.
            if (phoneNumber.isBlank()) return@safeSuspendCall
            val phoneContactPeerId = inspectContactPeer.findEquivalentPhonePeerId(phoneNumber).getOrThrow()
            if (phoneContactPeerId == null || phoneContactPeerId == contactId) return@safeSuspendCall
            linkPhoneContact(contactId, phoneContactPeerId).getOrThrow()
        }
}
