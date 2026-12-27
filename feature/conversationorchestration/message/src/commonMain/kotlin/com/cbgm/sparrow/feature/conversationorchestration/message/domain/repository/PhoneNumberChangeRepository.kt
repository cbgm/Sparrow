package com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository

/** Phone number changes in direct chats: whom to tell about the own one, and the line for a contact's one. */
interface PhoneNumberChangeRepository {
    /** The contacts this device has a direct chat with. */
    suspend fun findDirectChatContactIds(): Result<List<String>>

    /** Adds the line "[contactId] changed their number to [phoneNumber]" to the chat; [eventId] keeps it single. */
    suspend fun recordContactChange(
        conversationId: String,
        contactId: String,
        eventId: String,
        phoneNumber: String,
        atEpochMilliseconds: Long
    ): Result<Unit>
}
