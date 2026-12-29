package com.cbgm.sparrow.feature.media.device

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.cbgm.sparrow.core.util.coroutines.ioDispatcher
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import org.koin.compose.koinInject
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentInteractionController
import platform.UIKit.UIDocumentInteractionControllerDelegateProtocol
import platform.UIKit.UIViewController
import platform.darwin.NSObject

@Composable
actual fun rememberFileOpener(): FileOpener {
    val fileSystem = koinInject<FileSystem>()
    return remember(fileSystem) { IosFileOpener(fileSystem) }
}

/**
 * Shows a file in iOS's preview, which offers opening it in another app. The preview reads only a file by its address,
 * so Sparrow's encrypted file is decrypted into a short-lived copy (DecryptedFileCopies), deleted when the preview
 * closes.
 */
private class IosFileOpener(
    private val fileSystem: FileSystem
) : FileOpener {
    private var documentInteractionController: UIDocumentInteractionController? = null

    override suspend fun open(
        localFilePath: String,
        fileName: String,
        mimeType: String
    ): Result<Unit> =
        safeSuspendCall {
            val source = localFilePath.toPath()
            require(fileSystem.exists(source)) { "File does not exist: $localFilePath" }
            val copy = withContext(ioDispatcher) { DecryptedFileCopies.create(fileSystem, source, fileName) }
            openFile(copy)
        }

    override suspend fun open(
        bytes: ByteArray,
        fileName: String,
        mimeType: String
    ): Result<Unit> =
        safeSuspendCall {
            require(bytes.isNotEmpty()) {
                "File bytes must not be empty"
            }
            val copy = withContext(ioDispatcher) { DecryptedFileCopies.create(bytes, fileName) }
            openFile(copy)
        }

    private fun openFile(copy: Path) {
        val viewController =
            UIApplication.sharedApplication
                .keyWindow
                ?.rootViewController
                ?.topViewController()
                ?: run {
                    DecryptedFileCopies.delete(copy)
                    error("No UIViewController available")
                }

        val controller =
            UIDocumentInteractionController.interactionControllerWithURL(NSURL.fileURLWithPath(copy.toString()))

        controller.delegate =
            DocumentInteractionDelegate(viewController) { DecryptedFileCopies.delete(copy) }

        documentInteractionController = controller

        controller.presentPreviewAnimated(true)
    }
}

private class DocumentInteractionDelegate(
    private val viewController: UIViewController,
    private val onClosed: () -> Unit
) : NSObject(),
    UIDocumentInteractionControllerDelegateProtocol {
    override fun documentInteractionControllerViewControllerForPreview(
        controller: UIDocumentInteractionController
    ): UIViewController =
        viewController

    override fun documentInteractionControllerDidEndPreview(controller: UIDocumentInteractionController) {
        onClosed()
    }
}

private fun UIViewController.topViewController(): UIViewController {
    val presented = presentedViewController
    return presented?.topViewController() ?: this
}
