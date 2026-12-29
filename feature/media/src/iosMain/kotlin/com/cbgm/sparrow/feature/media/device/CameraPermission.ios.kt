package com.cbgm.sparrow.feature.media.device

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.requestAccessForMediaType
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/** Asks for the camera the first time; afterwards iOS answers at once with the user's earlier choice. */
@Composable
actual fun rememberCameraPermissionRequest(
    onPermissionGranted: () -> Unit,
    onPermissionDenied: () -> Unit
): () -> Unit {
    val currentOnGranted = rememberUpdatedState(onPermissionGranted)
    val currentOnDenied = rememberUpdatedState(onPermissionDenied)
    return remember {
        {
            AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { granted ->
                dispatch_async(dispatch_get_main_queue()) {
                    if (granted) currentOnGranted.value() else currentOnDenied.value()
                }
            }
        }
    }
}
