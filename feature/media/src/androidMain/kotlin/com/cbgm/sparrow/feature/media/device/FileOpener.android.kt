package com.cbgm.sparrow.feature.media.device

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.buffer
import org.koin.compose.koinInject
import java.io.File

@Composable
actual fun rememberFileOpener(): FileOpener {
    val context = LocalContext.current.applicationContext
    val fileSystem = koinInject<FileSystem>()

    return remember(context, fileSystem) {
        AndroidFileOpener(context, fileSystem)
    }
}

/**
 * Another app can only read a plain file: Sparrow's encrypted file is decrypted into a copy in the cache, which is
 * deleted with the next opening after [COPY_LIFETIME_MS].
 */
private class AndroidFileOpener(
    private val context: Context,
    private val fileSystem: FileSystem
) : FileOpener {
    override suspend fun open(
        localFilePath: String,
        fileName: String,
        mimeType: String
    ): Result<Unit> =
        safeSuspendCall {
            val source = localFilePath.toPath()
            require(fileSystem.metadataOrNull(source)?.isRegularFile == true) {
                "File does not exist: $localFilePath"
            }
            val copy = withContext(Dispatchers.IO) {
                newCopy(fileName).apply {
                    fileSystem.source(source).buffer().use { input ->
                        outputStream().use { output -> input.inputStream().copyTo(output) }
                    }
                }
            }

            openFile(
                file = copy,
                mimeType = mimeType
            )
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

            val file = withContext(Dispatchers.IO) { newCopy(fileName).apply { writeBytes(bytes) } }

            openFile(
                file = file,
                mimeType = mimeType
            )
        }

    private fun newCopy(fileName: String): File {
        val directory = File(context.cacheDir, COPY_DIRECTORY).apply { mkdirs() }
        val expiry = System.currentTimeMillis() - COPY_LIFETIME_MS
        directory.listFiles()?.filter { old -> old.lastModified() < expiry }?.forEach(File::delete)
        return File.createTempFile(TEMP_FILE_PREFIX, fileName.extensionSuffix(), directory)
    }

    private fun openFile(
        file: File,
        mimeType: String
    ) {
        val uri =
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

        val intent =
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(
                    uri,
                    mimeType.ifBlank { DEFAULT_MIME_TYPE }
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        context.startActivity(intent)
    }
}

private fun String.extensionSuffix(): String {
    val extension = substringAfterLast('.', missingDelimiterValue = "")
    return extension
        .takeIf(String::isNotBlank)
        ?.let { ".$it" }
        .orEmpty()
}

private const val TEMP_FILE_PREFIX = "sparrow-"
private const val COPY_DIRECTORY = "opened-files"
private const val COPY_LIFETIME_MS = 10L * 60 * 1_000
private const val DEFAULT_MIME_TYPE = "application/octet-stream"
