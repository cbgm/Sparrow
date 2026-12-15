package com.cbgm.sparrow.feature.contacts.device

import androidx.compose.runtime.Composable

/**
 * Returns a callback that opens the system's "new contact" screen with the given phone number pre-filled.
 * [onContactInserted] gets that number once a contact was saved there.
 */
@Composable
expect fun rememberDeviceContactInsertLauncher(
    onContactInserted: (phoneNumber: String) -> Unit
): (phoneNumber: String) -> Unit
