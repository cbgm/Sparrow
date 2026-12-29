package com.cbgm.sparrow.core.ui.device.document

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.uikit.LocalUIViewController
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSURL
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UniformTypeIdentifiers.UTTypeItem
import platform.darwin.NSObject

/**
 * The Files app's picker. It hands over a copy of the picked file in the app's temporary folder, so reading it needs no
 * access grant, also when the original is in cloud storage.
 */
@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun OpenDocumentLauncher(
    isPicking: Boolean,
    onDocument: (String?) -> Unit
) {
    val viewController = LocalUIViewController.current
    val callback = rememberUpdatedState(onDocument)
    val delegate = remember { OpenDocumentPickerDelegate { document -> callback.value(document) } }
    LaunchedEffect(isPicking) {
        if (isPicking) {
            val picker = UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeItem), asCopy = true)
            picker.delegate = delegate
            viewController.presentViewController(picker, animated = true, completion = null)
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private class OpenDocumentPickerDelegate(
    private val onPicked: (String?) -> Unit
) : NSObject(),
    UIDocumentPickerDelegateProtocol {
    override fun documentPicker(
        controller: UIDocumentPickerViewController,
        didPickDocumentsAtURLs: List<*>
    ) {
        controller.dismissViewControllerAnimated(true, completion = null)
        onPicked((didPickDocumentsAtURLs.firstOrNull() as? NSURL)?.absoluteString)
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
        controller.dismissViewControllerAnimated(true, completion = null)
        onPicked(null)
    }
}
