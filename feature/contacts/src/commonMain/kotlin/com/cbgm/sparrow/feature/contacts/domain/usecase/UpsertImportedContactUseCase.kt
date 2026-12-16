package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.model.Contact
import com.cbgm.sparrow.feature.contacts.domain.model.ImportContactRequest
import com.cbgm.sparrow.feature.contacts.domain.repository.ContactRepository

/** Stores a contact from an imported or scanned identity, merging it with a matching contact. */
class UpsertImportedContactUseCase(
    private val repository: ContactRepository
) {
    suspend operator fun invoke(request: ImportContactRequest): Result<Contact> = repository.upsertImportedContact(request)
}
