package com.cbgm.sparrow.feature.contacts.device

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import platform.Contacts.CNContactStore
import platform.Contacts.CNEntityType
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/** Asks iOS for phone book access (one permission for reading and writing); granted at once when it already is. */
@Composable
actual fun rememberDeviceContactsPermissionRequest(
    onPermissionGranted: () -> Unit,
    onPermissionDenied: () -> Unit
): () -> Unit {
    val currentOnPermissionGranted by rememberUpdatedState(onPermissionGranted)
    val currentOnPermissionDenied by rememberUpdatedState(onPermissionDenied)
    return remember {
        {
            if (hasContactsAccess()) {
                currentOnPermissionGranted()
            } else {
                CNContactStore().requestAccessForEntityType(CNEntityType.CNEntityTypeContacts) { _, _ ->
                    dispatch_async(dispatch_get_main_queue()) {
                        // Limited access (iOS 18) counts as granted too, so the status decides, not the flag.
                        if (hasContactsAccess()) currentOnPermissionGranted() else currentOnPermissionDenied()
                    }
                }
            }
        }
    }
}
