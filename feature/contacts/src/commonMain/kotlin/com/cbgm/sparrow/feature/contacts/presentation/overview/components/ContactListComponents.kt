package com.cbgm.sparrow.feature.contacts.presentation.overview.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.cbgm.sparrow.core.ui.component.SparrowApprovalButton
import com.cbgm.sparrow.core.ui.component.SparrowStatusBadge
import com.cbgm.sparrow.core.ui.component.SparrowSwipeRevealItem
import com.cbgm.sparrow.core.ui.component.SwipeRevealAction
import com.cbgm.sparrow.core.ui.theme.Alpha
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.circle
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.avatar.domain.model.AvatarTarget
import com.cbgm.sparrow.feature.avatar.presentation.component.SparrowAvatar
import com.cbgm.sparrow.feature.contacts.presentation.overview.model.ContactGroupUi
import com.cbgm.sparrow.feature.contacts.presentation.overview.model.ContactUi
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_missing
import com.cbgm.sparrow.resources.base_secure
import com.cbgm.sparrow.resources.feature_contacts_could_not_load_contacts
import com.cbgm.sparrow.resources.feature_contacts_no_contacts_hint
import com.cbgm.sparrow.resources.feature_contacts_no_contacts_yet
import com.cbgm.sparrow.resources.feature_contacts_no_phone_number
import com.cbgm.sparrow.resources.feature_contacts_sparrow_contact
import com.cbgm.sparrow.resources.feature_contacts_unnamed_contact
import org.jetbrains.compose.resources.stringResource

fun LazyListScope.contactGroups(
    groups: List<ContactGroupUi>,
    onContactClick: (ContactUi) -> Unit,
    trailingContent: @Composable (ContactUi) -> Unit,
    swipeActions: (ContactUi) -> List<SwipeRevealAction> = { emptyList() }
) {
    items(
        items = groups,
        key = ContactGroupUi::title
    ) { group ->
        ContactGroup(
            group = group,
            onContactClick = onContactClick,
            trailingContent = trailingContent,
            swipeActions = swipeActions
        )
    }
}

@Composable
fun ContactStatus(contact: ContactUi) {
    when {
        contact.deviceContactMissing -> {
            SparrowStatusBadge(
                text = stringResource(Res.string.base_missing),
                icon = Icons.Default.Warning,
                color = MaterialTheme.colorScheme.error
            )
        }

        contact.hasSparrowIdentity -> {
            SparrowStatusBadge(
                text = stringResource(Res.string.base_secure),
                icon = Icons.Default.Verified,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

@Composable
fun ContactSelectionCircle(
    selected: Boolean,
    enabled: Boolean = true
) {
    Box(
        modifier =
            Modifier
                .size(Dimens.ContactsScreen.contactStatusSize)
                .border(
                    width = Dimens.ContactsScreen.contactStatusStroke,
                    color =
                        when {
                            selected -> MaterialTheme.colorScheme.primary
                            enabled -> MaterialTheme.colorScheme.outline
                            else -> MaterialTheme.colorScheme.outline.copy(alpha = Alpha.ContactsScreen.outline)
                        },
                    shape = MaterialTheme.shapes.circle
                ).background(
                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    shape = MaterialTheme.shapes.circle
                ),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                modifier = Modifier.size(Dimens.ContactsScreen.contactStatusIconSize),
                tint = MaterialTheme.colorScheme.onPrimary
            )
        }
    }
}

@Composable
fun LoadingContactsContent(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun EmptyContactsContent(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
        ) {
            Box(
                modifier =
                    Modifier
                        .size(Dimens.ContactsScreen.emptyStateIconContainerSize)
                        .background(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = Alpha.ContactsScreen.secureBackground),
                            shape = MaterialTheme.shapes.circle
                        ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Contacts,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(Dimens.ContactsScreen.emptyStateIconSize)
                )
            }

            Text(
                text = stringResource(Res.string.feature_contacts_no_contacts_yet),
                modifier = Modifier.padding(top = MaterialTheme.spacing.small),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Text(
                text = stringResource(Res.string.feature_contacts_no_contacts_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = Alpha.OpaqueText),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun ContactsErrorContent(
    message: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: () -> Unit = {}
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
        ) {
            Text(
                text = stringResource(Res.string.feature_contacts_could_not_load_contacts),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground
            )

            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )

            actionText?.let { text ->
                SparrowApprovalButton(
                    onClick = onAction,
                    text = text
                )
            }
        }
    }
}

@Composable
private fun ContactGroup(
    group: ContactGroupUi,
    onContactClick: (ContactUi) -> Unit,
    trailingContent: @Composable (ContactUi) -> Unit,
    swipeActions: (ContactUi) -> List<SwipeRevealAction>
) {
    Column {
        Text(
            text = group.title,
            modifier =
                Modifier.padding(
                    start = MaterialTheme.spacing.screenPadding,
                    bottom = MaterialTheme.spacing.small
                ),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.background,
            tonalElevation = Dimens.Base.zero,
            shadowElevation = Dimens.Base.zero
        ) {
            Column {
                group.contacts.forEachIndexed { index, contact ->
                    ContactListItem(
                        contact = contact,
                        onClick = {
                            onContactClick(contact)
                        },
                        trailingContent = {
                            trailingContent(contact)
                        },
                        swipeActions = swipeActions(contact),
                        showDivider = index < group.contacts.lastIndex
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactListItem(
    contact: ContactUi,
    onClick: () -> Unit,
    trailingContent: @Composable () -> Unit,
    swipeActions: List<SwipeRevealAction>,
    showDivider: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        SparrowSwipeRevealItem(actions = swipeActions) {
            ListItem(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onClick),
                leadingContent = {
                    SparrowAvatar(
                        name = contact.displayName ?: "?",
                        target = AvatarTarget.User(contact.id)
                    )
                },
                headlineContent = {
                    Text(
                        text =
                            contact.displayName
                                ?: stringResource(Res.string.feature_contacts_unnamed_contact),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                supportingContent = {
                    Text(
                        text =
                            contact.preferredPhoneNumber
                                ?: if (contact.hasSparrowIdentity) {
                                    stringResource(Res.string.feature_contacts_sparrow_contact)
                                } else {
                                    stringResource(Res.string.feature_contacts_no_phone_number)
                                },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingContent = trailingContent,
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
        }

        if (showDivider) {
            HorizontalDivider(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = MaterialTheme.spacing.listDividerStart),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = Alpha.itemDivider)
            )
        }
    }
}
