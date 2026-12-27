package com.cbgm.sparrow.feature.contacts.device

import androidx.compose.runtime.Composable

/**
 * Returns a callback that opens the system's editor of the phone book contact `deviceContactId` with `phoneNumber`
 * added. [onContactEdited] runs when the editor closes, saved or not.
 */
@Composable
expect fun rememberDeviceContactEditLauncher(
    onContactEdited: () -> Unit
): (deviceContactId: String, phoneNumber: String) -> Unit
