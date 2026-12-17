package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.contacts.domain.repository.ContactRepository
import com.cbgm.sparrow.feature.contacts.domain.repository.DeviceContactWriterRepository

/**
 * Writes the new number a contact told into its phone book entry, in place of the number Sparrow knows it by. True when
 * the phone book was changed; false when Sparrow may not write it or the contact is not in the phone book.
 */
class ReplacePhoneBookNumberUseCase(
    private val contactRepository: ContactRepository,
    private val deviceContactWriterRepository: DeviceContactWriterRepository
) {
    suspend operator fun invoke(
        contactId: String,
        newPhoneNumber: String
    ): Result<Boolean> =
        safeSuspendCall(logFailure = false) {
            val contact = contactRepository.getContact(contactId).getOrThrow() ?: return@safeSuspendCall false
            val deviceContactId = contact.deviceContactId ?: return@safeSuspendCall false
            val oldPhoneNumber =
                contact.phoneNumbers.firstOrNull { number -> number.id == contact.preferredPhoneNumberId }?.value
                    ?: contact.phoneNumbers.firstOrNull()?.value
            deviceContactWriterRepository
                .replacePhoneNumber(deviceContactId, oldPhoneNumber, newPhoneNumber)
                .getOrThrow()
        }
}
