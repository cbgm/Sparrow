package com.cbgm.sparrow.feature.backup.device

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.uikit.LocalUIViewController
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSURL
import platform.UIKit.UIActivityViewController
import platform.UIKit.popoverPresentationController

/** iOS's share sheet (AirDrop, mail, Files or another app) for the backup file. */
@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun BackupShareLauncher(
    document: String?,
    onClosed: () -> Unit
) {
    val viewController = LocalUIViewController.current
    val callback = rememberUpdatedState(onClosed)
    LaunchedEffect(document) {
        val file = document?.let { address -> NSURL.URLWithString(address) } ?: return@LaunchedEffect
        val sheet = UIActivityViewController(activityItems = listOf(file), applicationActivities = null)
        sheet.completionWithItemsHandler = { _, _, _, _ -> callback.value() }
        // On an iPad the sheet is a popover and needs a place to point at.
        sheet.popoverPresentationController?.apply {
            sourceView = viewController.view
            sourceRect = CGRectMake(0.0, 0.0, 1.0, 1.0)
        }
        viewController.presentViewController(sheet, animated = true, completion = null)
    }
}
