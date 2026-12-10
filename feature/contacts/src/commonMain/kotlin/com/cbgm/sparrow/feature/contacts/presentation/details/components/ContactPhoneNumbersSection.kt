package com.cbgm.sparrow.feature.contacts.presentation.details.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.ui.component.SparrowSectionLabel
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.contacts.presentation.details.model.ContactPhoneNumberUi
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_phone_numbers
import com.cbgm.sparrow.resources.feature_contacts_no_phone_numbers_stored
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ContactPhoneNumbersSection(
    phoneNumbers: List<ContactPhoneNumberUi>,
    preferredPhoneNumberId: String?,
    onCopyPhoneNumber: (String) -> Unit,
    showTitle: Boolean = true
) {
    if (showTitle) {
        SparrowSectionLabel(text = stringResource(Res.string.base_phone_numbers))
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
    }

    if (phoneNumbers.isEmpty()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.medium
        ) {
            Text(
                text = stringResource(Res.string.feature_contacts_no_phone_numbers_stored),
                modifier = Modifier.padding(MaterialTheme.spacing.medium),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
            phoneNumbers.forEach { phoneNumber ->
                ContactPhoneNumberRow(
                    phoneNumber = phoneNumber,
                    isPreferred = phoneNumber.id == preferredPhoneNumberId,
                    onCopy = onCopyPhoneNumber
                )
            }
        }
    }
}

@Preview
@Composable
private fun ContactPhoneNumbersSectionPreview() {
    SparrowTheme {
        ContactPhoneNumbersSection(
            phoneNumbers = listOf(ContactDetailsPreviewData.phoneNumber),
            preferredPhoneNumberId = ContactDetailsPreviewData.phoneNumber.id,
            onCopyPhoneNumber = {}
        )
    }
}
