package com.cbgm.sparrow.core.ui.navigation

import kotlinx.serialization.Serializable

sealed interface AppRoute {
    @Serializable
    data object Startup : AppRoute

    @Serializable
    data object Main : AppRoute

    @Serializable
    data class MessageSearch(
        val conversationId: String? = null
    ) : AppRoute

    @Serializable
    data class MessageSafetyDetails(
        val messageId: String,
        val levelId: String,
        val reasonIds: String,
        val focusReasonId: String? = null,
        val contactId: String? = null
    ) : AppRoute

    @Serializable
    data class Chat(
        val conversationId: String,
        val contactId: String,
        val contactName: String,
        val targetMessageId: String? = null
    ) : AppRoute

    @Serializable
    data class GroupConversation(
        val conversationId: String,
        val targetMessageId: String? = null
    ) : AppRoute

    @Serializable
    data class ContactDetails(
        val conversationId: String,
        val contactId: String,
        val openVerification: Boolean = false
    ) : AppRoute

    @Serializable
    data class GroupDetails(
        val conversationId: String,
        val requestLeave: Boolean = false
    ) : AppRoute

    @Serializable
    data object IdentityKeys : AppRoute

    @Serializable
    data object Backup : AppRoute

    @Serializable
    data object ShareIdentity : AppRoute

    @Serializable
    data object ChangePhoneNumber : AppRoute

    @Serializable
    data class ImportContact(
        val scannedIdentity: String? = null,
        val contactId: String? = null
    ) : AppRoute

    @Serializable
    data class ScanIdentity(
        val contactId: String? = null,
        val previousScannedIdentity: String? = null
    ) : AppRoute

    @Serializable
    data object PrivacyPolicy : AppRoute

    @Serializable
    data object DataDisclaimer : AppRoute

    @Serializable
    data object Licenses : AppRoute

    @Serializable
    data object DeveloperMenu : AppRoute

    @Serializable
    data object DeveloperNodes : AppRoute

    @Serializable
    data object DeveloperErrorLog : AppRoute

    @Serializable
    data object AutoReplySettings : AppRoute

    @Serializable
    data object AppLockSettings : AppRoute

    @Serializable
    data object ControlPlanes : AppRoute

    @Serializable
    data object PreferredNode : AppRoute

    @Serializable
    data object CircuitHops : AppRoute

    @Serializable
    data object AppLock : AppRoute

    @Serializable
    data class FilePicker(
        val sessionId: String
    ) : AppRoute

    @Serializable
    data object AttachmentStorage : AppRoute

    @Serializable
    data class CreatePoll(
        val groupId: String
    ) : AppRoute

    @Serializable
    data class CreateExpense(
        val groupId: String,
        val expenseId: String? = null
    ) : AppRoute

    @Serializable
    data class ExpenseOverview(
        val groupId: String
    ) : AppRoute

    @Serializable
    data class Payment(
        val groupId: String,
        val boardId: String,
        val fromMemberId: String,
        val toMemberId: String,
        val amountMinor: Long,
        val transferId: String? = null
    ) : AppRoute

    @Serializable
    data class ExpenseDetail(
        val groupId: String,
        val expenseId: String
    ) : AppRoute

    @Serializable
    data class AttachmentManagement(
        val conversationId: String
    ) : AppRoute

    @Serializable
    data object BlockedContacts : AppRoute

    /** The chat with yourself, kept only on this phone; [targetMessageId] scrolls to a note (from search). */
    @Serializable
    data class Notes(
        val targetMessageId: String? = null
    ) : AppRoute

    /** "Send to": picks the chat for what another app shared. */
    @Serializable
    data object ShareTarget : AppRoute

    @Serializable
    data class Invitations(
        val showOutgoing: Boolean = false
    ) : AppRoute
}
