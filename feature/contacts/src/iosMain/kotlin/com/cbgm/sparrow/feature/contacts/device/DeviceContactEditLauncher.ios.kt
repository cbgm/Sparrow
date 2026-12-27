package com.cbgm.sparrow.feature.contacts.device

import androidx.compose.runtime.Composable

/** iOS does not read the phone book yet, so no contact is linked to it and there is nothing to edit. */
@Composable
actual fun rememberDeviceContactEditLauncher(
    onContactEdited: () -> Unit
): (deviceContactId: String, phoneNumber: String) -> Unit = { _, _ -> }
