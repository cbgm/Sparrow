package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall

/** The name that labels a sender's attachments: contact name, then phone number, then the claimed number. */
class ResolveSenderDisplayNameUseCase(
    private val getContact: GetContactUseCase
) {
    suspend operator fun invoke(contactId: String, claimedPhoneNumber: String?): Result<String> =
        safeSuspendCall(logFailure = false) {
            getContact(contactId).getOrThrow()?.let { contact ->
                contact.displayName?.takeIf(String::isNotBlank) ?: contact.preferredPhoneNumber?.value
            } ?: claimedPhoneNumber?.takeIf(String::isNotBlank) ?: contactId
        }
}
