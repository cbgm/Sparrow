package com.cbgm.sparrow.feature.chats.presentation.direct.mapper

import com.cbgm.sparrow.core.base.message.domain.model.MessageContentStatus
import com.cbgm.sparrow.core.base.messagepart.domain.model.File
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.base.messagepart.domain.model.Text
import com.cbgm.sparrow.core.util.time.formatMessageTime
import com.cbgm.sparrow.feature.chats.domain.model.direct.ContactSecurityState
import com.cbgm.sparrow.feature.chats.domain.model.direct.DirectConversation
import com.cbgm.sparrow.feature.chats.domain.model.direct.DirectMessage
import com.cbgm.sparrow.feature.chats.domain.model.direct.resolveDirectComposerState
import com.cbgm.sparrow.feature.chats.domain.model.group.ChatMessageType
import com.cbgm.sparrow.feature.chats.domain.model.isEditable
import com.cbgm.sparrow.feature.chats.presentation.common.history.mapper.toMessagePartsUi
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageBubbleUi
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageReactionUi
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageReplyUi
import com.cbgm.sparrow.feature.chats.presentation.direct.model.DirectConversationUiState
import com.cbgm.sparrow.feature.contacts.domain.model.Contact
import com.cbgm.sparrow.feature.contacts.domain.model.ContactPhoneNumber
import com.cbgm.sparrow.feature.contacts.domain.model.DeviceContactLinkStatus
import com.cbgm.sparrow.feature.identity.domain.model.ContactVerificationStatus
import com.cbgm.sparrow.feature.identity.domain.model.DirectIdentitySetupMode
import com.cbgm.sparrow.feature.identity.domain.model.IdentityHandshakeState
import com.cbgm.sparrow.feature.identity.domain.model.KeyExchangeStatus
import com.cbgm.sparrow.feature.identity.domain.model.RemotePeerIdentity
import com.cbgm.sparrow.feature.safety.domain.model.MessageSafetyAssessment
import com.cbgm.sparrow.feature.safety.presentation.details.mapper.toMessageSafetyWarningUi

/** The contact's name, else its phone number, else the name the chat was opened with, else [unknownContactName]. */
internal fun resolveContactName(
    contact: Contact?,
    fallbackContactName: String,
    unknownContactName: String
): String =
    contact
        ?.displayName
        ?.takeIf(String::isNotBlank)
        ?: contact?.preferredPhoneNumber?.value
        ?: fallbackContactName.takeIf(String::isNotBlank)
        ?: unknownContactName

internal fun DirectMessage.toMessageBubbleUi(
    safetyAssessments: Map<String, MessageSafetyAssessment>,
    reply: MessageReplyUi? = null,
    contactName: String? = null,
    /** The numbers of the contact's phone book entry; null when the contact is not in the phone book. */
    phoneBookNumbers: List<String>? = null
): MessageBubbleUi {
    val partsUi = parts.toMessagePartsUi()
    val changedNumber = parts.filterIsInstance<Text>().firstOrNull()?.text.takeIf {
        type == ChatMessageType.CONTACT_PHONE_NUMBER_CHANGED
    }

    return MessageBubbleUi(
        id = id,
        isMine = isMine,
        security = security,
        contentStatus = contentStatus,
        deliveryStatus = deliveryStatus,
        time = formatMessageTime(timestamp),
        writtenAt = timestamp,
        canEdit = type == ChatMessageType.USER && isEditable(),
        // A line in the history names the contact.
        senderName = contactName.takeIf { type != ChatMessageType.USER },
        type = type,
        offersPhoneBookUpdate =
            changedNumber != null && phoneBookNumbers != null &&
                phoneBookNumbers.none { number -> number.isSamePhoneNumber(changedNumber) },
        safetyWarning =
            if (isMine || type != ChatMessageType.USER || contentStatus != MessageContentStatus.READABLE) {
                null
            } else {
                safetyAssessments[id]?.toMessageSafetyWarningUi()
            },
        reply = reply,
        reactions = reactions.groupBy { it.emoji }.map { (emoji, values) ->
            MessageReactionUi(emoji = emoji, count = values.size, reactedByMe = values.any { it.isMine })
        },
        parts = partsUi
    )
}

/** Compared by their last digits, so a number written with a national prefix matches its international form. */
private fun String.isSamePhoneNumber(other: String): Boolean {
    val digits = filter(Char::isDigit)
    val otherDigits = other.filter(Char::isDigit)
    if (digits.isEmpty() || otherDigits.isEmpty()) return false
    return digits.takeLast(COMPARED_PHONE_DIGITS) == otherDigits.takeLast(COMPARED_PHONE_DIGITS)
}

private const val COMPARED_PHONE_DIGITS = 9

internal fun String?.toDirectReplyPreview(
    conversation: DirectConversation?,
    contactName: String
): MessageReplyUi? =
    toDirectReplyPreview(conversation?.messages.orEmpty().associateBy(DirectMessage::id), contactName)

internal fun String?.toDirectReplyPreview(
    messagesById: Map<String, DirectMessage>,
    contactName: String
): MessageReplyUi? =
    this?.let { messageId ->
        val target = messagesById[messageId]
        MessageReplyUi(
            messageId = messageId,
            isMine = target?.isMine,
            senderName = target?.takeUnless(DirectMessage::isMine)?.let { contactName },
            previewText = target?.parts.toReplyPreviewText()
        )
    }

private fun List<MessagePart>?.toReplyPreviewText(): String? =
    this
        ?.filterIsInstance<Text>()
        ?.firstOrNull()
        ?.text
        ?.takeIf(String::isNotBlank)
        ?: this
            ?.filterIsInstance<File>()
            ?.firstOrNull()
            ?.fileName
            ?.takeIf(String::isNotBlank)

internal fun RemotePeerIdentity?.toContactSecurityState(): ContactSecurityState {
    val identity = this ?: return ContactSecurityState.NO_REMOTE_PUBLIC_KEYS

    if (identity.keyExchangeStatus != KeyExchangeStatus.MUTUAL) {
        return ContactSecurityState.ONE_WAY_KEYS
    }

    val verifiedByMe = identity.verificationStatus == ContactVerificationStatus.VERIFIED
    val verifiedByContact = identity.verifiedByContact

    return when {
        verifiedByMe && verifiedByContact -> ContactSecurityState.MUTUAL_KEYS_VERIFIED
        verifiedByMe -> ContactSecurityState.MUTUAL_KEYS_VERIFIED_BY_ME
        verifiedByContact -> ContactSecurityState.MUTUAL_KEYS_VERIFIED_BY_CONTACT
        else -> ContactSecurityState.MUTUAL_KEYS_UNVERIFIED
    }
}

internal fun isDirectChatAuthorized(
    identityHandshakeState: IdentityHandshakeState?
): Boolean =
    identityHandshakeState == IdentityHandshakeState.WAITING_FOR_READY ||
        identityHandshakeState == IdentityHandshakeState.MUTUAL_UNVERIFIED

internal fun toDirectConversationUiState(
    contactId: String,
    fallbackContactName: String,
    conversation: DirectConversation?,
    contact: Contact?,
    remoteIdentity: RemotePeerIdentity?,
    handshake: IdentityHandshakeState?,
    canQueueMessages: Boolean,
    setupMode: DirectIdentitySetupMode,
    localIdentityShared: Boolean = false,
    safetyAssessments: Map<String, MessageSafetyAssessment>,
    unknownContactName: String
): DirectConversationUiState {
    val isChatAuthorized = isDirectChatAuthorized(handshake)
    val composerState =
        resolveDirectComposerState(
            hasConversation = conversation != null,
            isChatAuthorized = isChatAuthorized,
            canQueueMessages = canQueueMessages
        )

    val contactName = resolveContactName(contact, fallbackContactName, unknownContactName)
    val phoneBookContactId =
        contact?.deviceContactId?.takeIf { contact.deviceContactLinkStatus == DeviceContactLinkStatus.LINKED }
    val phoneBookNumbers = contact?.phoneNumbers?.map(ContactPhoneNumber::value)?.takeIf { phoneBookContactId != null }
    val conversationMessages = conversation?.messages.orEmpty()
    val messagesById = conversationMessages.associateBy(DirectMessage::id)

    return DirectConversationUiState(
        contactId = contactId,
        contactName = contactName,
        messages =
            buildList {
                for (message in conversationMessages.asReversed()) {
                    add(
                        message.toMessageBubbleUi(
                            safetyAssessments = safetyAssessments,
                            reply = message.replyToMessageId.toDirectReplyPreview(messagesById, contactName),
                            contactName = contactName,
                            phoneBookNumbers = phoneBookNumbers
                        )
                    )
                }
            },
        contactSecurityState = resolveDirectSecurityState(
            identity = remoteIdentity,
            setupMode = setupMode,
            localIdentityShared = localIdentityShared,
            handshake = handshake
        ),
        identitySetupMode = setupMode,
        isLoading = conversation == null,
        isChatAuthorized = isChatAuthorized,
        composerState = composerState,
        phoneBookContactId = phoneBookContactId
    )
}

/** Share progress is independent from imported remote keys. Never promote keys or trust here. */
internal fun resolveDirectSecurityState(
    identity: RemotePeerIdentity?,
    setupMode: DirectIdentitySetupMode,
    localIdentityShared: Boolean,
    handshake: IdentityHandshakeState?
): ContactSecurityState {
    val keys = identity.toContactSecurityState()
    if (identity?.locallyImported == true && identity.keyExchangeStatus == KeyExchangeStatus.MUTUAL) {
        return keys
    }
    val shared = localIdentityShared || (
        setupMode == DirectIdentitySetupMode.AUTOMATIC_INVITATION &&
            handshake in setOf(
                IdentityHandshakeState.WAITING_FOR_READY,
                IdentityHandshakeState.MUTUAL_UNVERIFIED
            )
    )
    return when {
        shared && identity?.locallyImported == true -> ContactSecurityState.ONE_WAY_KEYS
        shared -> ContactSecurityState.LOCAL_IDENTITY_SHARED
        else -> ContactSecurityState.NO_REMOTE_PUBLIC_KEYS
    }
}
