package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.model.Contact
import com.cbgm.sparrow.feature.contacts.domain.repository.ContactRepository

/** The contact with this phone number; a new one when there is none. */
class FindOrCreateContactByPhoneNumberUseCase(
    private val repository: ContactRepository
) {
    suspend operator fun invoke(phoneNumber: String): Result<Contact> = repository.findOrCreateByPhoneNumber(phoneNumber)
}
