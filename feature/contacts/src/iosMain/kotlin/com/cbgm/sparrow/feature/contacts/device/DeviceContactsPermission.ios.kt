package com.cbgm.sparrow.feature.contacts.device

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/** iOS does not read or write the phone book yet, so access is treated as denied and callers take their fallback. */
@Composable
actual fun rememberDeviceContactsPermissionRequest(
    onPermissionGranted: () -> Unit,
    onPermissionDenied: () -> Unit
): () -> Unit {
    val currentOnPermissionDenied by rememberUpdatedState(onPermissionDenied)
    return remember { { currentOnPermissionDenied() } }
}
