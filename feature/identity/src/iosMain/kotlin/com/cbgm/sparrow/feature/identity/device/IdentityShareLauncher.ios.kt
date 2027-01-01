package com.cbgm.sparrow.feature.identity.device

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController

/** Opens the iOS share sheet with the identity text; [shareTitle] has no place there, as on iOS the sheet has none. */
@Composable
actual fun rememberIdentityShareLauncher(
    encodedIdentity: String,
    shareTitle: String
): () -> Unit {
    val currentEncodedIdentity by rememberUpdatedState(encodedIdentity)

    return remember {
        {
            val payload = currentEncodedIdentity.trim()
            val presenter = topViewController()
            if (payload.isNotEmpty() && presenter != null) {
                val shareSheet = UIActivityViewController(activityItems = listOf(payload), applicationActivities = null)
                presenter.presentViewController(shareSheet, animated = true, completion = null)
            }
        }
    }
}

private fun topViewController(): UIViewController? {
    var controller = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (controller?.presentedViewController != null) {
        controller = controller.presentedViewController
    }
    return controller
}
