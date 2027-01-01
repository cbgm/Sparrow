package com.cbgm.sparrow.feature.media.device

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.uikit.LocalUIViewController
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeCall
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSURL
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UniformTypeIdentifiers.UTTypeItem
import platform.darwin.NSObject

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberSystemFilePickerLauncher(
    allowsMultiple: Boolean,
    onPicked: (List<String>) -> Unit,
    onError: (String) -> Unit
): SystemFilePickerLauncher {
    val viewController = LocalUIViewController.current
    val currentOnPicked = rememberUpdatedState(onPicked)
    val currentOnError = rememberUpdatedState(onError)
    val delegate = remember { SystemFilePickerDelegate { references -> currentOnPicked.value(references) } }

    return remember(viewController, delegate, allowsMultiple) {
        object : SystemFilePickerLauncher {
            override fun launch() {
                safeCall(logFailure = false) {
                    val picker = UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeItem), asCopy = false)
                    picker.allowsMultipleSelection = allowsMultiple
                    picker.delegate = delegate
                    viewController.presentViewController(picker, animated = true, completion = null)
                }.onFailure { error ->
                    SparrowLog.error("SystemFilePicker", "The file picker could not be opened", error)
                    currentOnError.value(error.message ?: "The file picker could not be opened")
                }
            }
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private class SystemFilePickerDelegate(
    private val onPicked: (List<String>) -> Unit
) : NSObject(),
    UIDocumentPickerDelegateProtocol {
    override fun documentPicker(
        controller: UIDocumentPickerViewController,
        didPickDocumentsAtURLs: List<*>
    ) {
        controller.dismissViewControllerAnimated(true, completion = null)
        onPicked(didPickDocumentsAtURLs.mapNotNull { url -> (url as? NSURL)?.absoluteString })
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
        controller.dismissViewControllerAnimated(true, completion = null)
        onPicked(emptyList())
    }
}
