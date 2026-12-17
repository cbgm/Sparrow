package com.cbgm.sparrow.feature.chats.presentation.common.history.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.ui.component.SparrowLink
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.chats.domain.model.group.ChatMessageType
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_chats_contact_phone_number_changed_message
import com.cbgm.sparrow.resources.feature_chats_contact_phone_number_update_phone_book
import com.cbgm.sparrow.resources.feature_chats_group_change_dropped_message
import com.cbgm.sparrow.resources.feature_chats_group_member_added_message
import com.cbgm.sparrow.resources.feature_chats_group_member_left_message
import com.cbgm.sparrow.resources.feature_chats_group_member_removed_message
import com.cbgm.sparrow.resources.feature_chats_group_unknown_member
import com.cbgm.sparrow.resources.feature_chats_group_you_left_message
import com.cbgm.sparrow.resources.feature_chats_group_you_were_removed_message
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MembershipSystemMessage(
    type: ChatMessageType,
    memberName: String?,
    modifier: Modifier = Modifier,
    /** With [ChatMessageType.CONTACT_PHONE_NUMBER_CHANGED]: the contact's new number. */
    phoneNumber: String? = null,
    /** Set for a contact from the phone book: offers to add [phoneNumber] there. */
    onUpdatePhoneBook: ((String) -> Unit)? = null
) {
    val text = getSystemMessage(type, memberName, phoneNumber)

    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = MaterialTheme.spacing.small),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.Center
        )
        if (onUpdatePhoneBook != null && !phoneNumber.isNullOrBlank()) {
            SparrowLink(
                text = stringResource(Res.string.feature_chats_contact_phone_number_update_phone_book),
                onClick = { onUpdatePhoneBook(phoneNumber) }
            )
        }
    }
}

@Composable
private fun resolvedMemberName(memberName: String?): String =
    memberName?.takeIf(String::isNotBlank) ?: stringResource(Res.string.feature_chats_group_unknown_member)

@Composable
private fun getSystemMessage(
    type: ChatMessageType,
    memberName: String?,
    phoneNumber: String?
) = when (type) {
    ChatMessageType.GROUP_MEMBER_ADDED ->
        stringResource(Res.string.feature_chats_group_member_added_message, resolvedMemberName(memberName))

    ChatMessageType.GROUP_MEMBER_REMOVED ->
        stringResource(Res.string.feature_chats_group_member_removed_message, resolvedMemberName(memberName))

    ChatMessageType.LOCAL_GROUP_MEMBERSHIP_REMOVED ->
        stringResource(Res.string.feature_chats_group_you_were_removed_message)

    ChatMessageType.GROUP_MEMBER_LEFT ->
        stringResource(Res.string.feature_chats_group_member_left_message, resolvedMemberName(memberName))

    ChatMessageType.LOCAL_GROUP_MEMBERSHIP_LEFT ->
        stringResource(Res.string.feature_chats_group_you_left_message)

    ChatMessageType.LOCAL_GROUP_CHANGE_DROPPED ->
        stringResource(Res.string.feature_chats_group_change_dropped_message)

    ChatMessageType.CONTACT_PHONE_NUMBER_CHANGED ->
        stringResource(
            Res.string.feature_chats_contact_phone_number_changed_message,
            resolvedMemberName(memberName),
            phoneNumber.orEmpty()
        )

    ChatMessageType.USER -> ""
}

@Preview
@Composable
private fun MembershipSystemMessageAddedPreview() {
    SparrowTheme {
        MembershipSystemMessage(
            type = ChatMessageType.GROUP_MEMBER_ADDED,
            memberName = "Alex"
        )
    }
}

@Preview
@Composable
private fun MembershipSystemMessagePreview() {
    SparrowTheme {
        MembershipSystemMessage(
            type = ChatMessageType.GROUP_MEMBER_REMOVED,
            memberName = "Alex"
        )
    }
}

@Preview
@Composable
private fun MembershipSystemMessageLeftPreview() {
    SparrowTheme {
        MembershipSystemMessage(
            type = ChatMessageType.GROUP_MEMBER_LEFT,
            memberName = "Alex"
        )
    }
}
