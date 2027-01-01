package com.cbgm.sparrow.feature.backup.device

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.uikit.LocalUIViewController
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSURL
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UniformTypeIdentifiers.UTTypeFolder
import platform.darwin.NSObject

/**
 * The Files app's folder picker: the backup goes into the folder the user picks, for example in iCloud Drive or on a USB
 * drive, so it survives deleting the app. The picked folder stays accessible for the rest of the process, so
 * IosBackupDocumentDataSource can write the file into it.
 */
@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun BackupDocumentLauncher(
    requestId: Int,
    fileName: String,
    onDestination: (String?) -> Unit
) {
    val viewController = LocalUIViewController.current
    val callback = rememberUpdatedState(onDestination)
    val currentFileName = rememberUpdatedState(fileName)
    val delegate = remember {
        BackupFolderPickerDelegate { folder ->
            callback.value(folder?.let { picked -> destinationIn(picked, currentFileName.value) })
        }
    }
    LaunchedEffect(requestId) {
        if (requestId > 0) {
            val picker = UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeFolder))
            picker.delegate = delegate
            viewController.presentViewController(picker, animated = true, completion = null)
        }
    }
}

// The picked folder, held with its access grant until another folder is picked: the backup is written into it later.
private var pickedFolder: NSURL? = null

/** The backup file's address in [folder], or null when the folder cannot be written. */
private fun destinationIn(folder: NSURL, fileName: String): String? {
    pickedFolder?.stopAccessingSecurityScopedResource()
    pickedFolder = null
    if (!folder.startAccessingSecurityScopedResource()) return null
    pickedFolder = folder
    return folder.URLByAppendingPathComponent(fileName)?.absoluteString
}

@OptIn(ExperimentalForeignApi::class)
private class BackupFolderPickerDelegate(
    private val onPicked: (NSURL?) -> Unit
) : NSObject(),
    UIDocumentPickerDelegateProtocol {
    override fun documentPicker(
        controller: UIDocumentPickerViewController,
        didPickDocumentsAtURLs: List<*>
    ) {
        controller.dismissViewControllerAnimated(true, completion = null)
        onPicked(didPickDocumentsAtURLs.firstOrNull() as? NSURL)
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
        controller.dismissViewControllerAnimated(true, completion = null)
        onPicked(null)
    }
}
