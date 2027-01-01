package com.cbgm.sparrow.feature.embedding.data.platform

import com.cbgm.sparrow.core.util.coroutines.ioDispatcher
import com.cbgm.sparrow.feature.embedding.domain.model.LocalEmbeddingModel
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.buffer
import okio.use

/**
 * Downloads the pinned embedding model like AndroidLocalEmbeddingModelDownloader: resumable from the partial file, then
 * verified against its SHA-256. iOS gives no background work for this, so the download runs while Sparrow is open and
 * continues from where it stopped next time.
 */
internal class IosLocalEmbeddingModelDownloader(
    private val modelFiles: IosLocalEmbeddingModelFiles
) {
    private val fileSystem = FileSystem.SYSTEM

    suspend fun downloadAndVerify(onProgress: suspend (Float?) -> Unit) {
        withContext(ioDispatcher) {
            modelFiles.ensureDirectory()
            val client = HttpClient(Darwin) { expectSuccess = false }
            try {
                download(client, onProgress)
            } finally {
                client.close()
            }
            currentCoroutineContext().ensureActive()
            modelFiles.promoteVerifiedDownload(modelFiles.sha256(modelFiles.partialFile))
            onProgress(1f)
        }
    }

    private suspend fun download(client: HttpClient, onProgress: suspend (Float?) -> Unit) {
        var existingBytes = fileSystem.metadataOrNull(modelFiles.partialFile)?.size ?: 0L
        val complete = request(client, existingBytes, onProgress)
        if (!complete) {
            // The partial file does not fit the model on the server any more: start over.
            fileSystem.delete(modelFiles.partialFile, mustExist = false)
            existingBytes = 0L
            check(request(client, existingBytes, onProgress)) { "Local embedding model download failed" }
        }
    }

    /** False when the server refused the range of the partial file and it has to be downloaded again. */
    private suspend fun request(client: HttpClient, existingBytes: Long, onProgress: suspend (Float?) -> Unit): Boolean =
        client.prepareGet(LocalEmbeddingModel.MODEL_URL) {
            header(HttpHeaders.AcceptEncoding, "identity")
            if (existingBytes > 0L) header(HttpHeaders.Range, "bytes=$existingBytes-")
        }.execute { response ->
            if (existingBytes > 0L && response.status == HttpStatusCode.RequestedRangeNotSatisfiable) {
                val remoteSize = response.headers[HttpHeaders.ContentRange]?.substringAfter("*/", "")?.toLongOrNull()
                if (remoteSize == existingBytes) {
                    onProgress(1f)
                    return@execute true
                }
                return@execute false
            }
            check(response.status.value in 200..299) { "Model download failed with HTTP ${response.status.value}" }

            val append = existingBytes > 0L && response.status == HttpStatusCode.PartialContent
            var downloadedBytes = if (append) existingBytes else 0L
            val expectedBytes = response.contentLength()?.takeIf { it > 0L }?.let { it + downloadedBytes }
            onProgress(expectedBytes?.let { downloadedBytes.toFloat() / it.toFloat() })

            val channel = response.bodyAsChannel()
            val sink = if (append) fileSystem.appendingSink(modelFiles.partialFile) else fileSystem.sink(modelFiles.partialFile)
            sink.buffer().use { output ->
                val buffer = ByteArray(BUFFER_SIZE)
                var lastPercent = percent(downloadedBytes, expectedBytes)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = channel.readAvailable(buffer, 0, buffer.size)
                    if (count < 0) break
                    if (count == 0) continue
                    output.write(buffer, 0, count)
                    downloadedBytes += count
                    val current = percent(downloadedBytes, expectedBytes)
                    if (current == null || current != lastPercent) {
                        lastPercent = current
                        onProgress(expectedBytes?.let { downloadedBytes.toFloat() / it.toFloat() })
                    }
                }
            }

            check(downloadedBytes > 0L) { "Downloaded local embedding model is empty" }
            if (expectedBytes != null) {
                check(downloadedBytes == expectedBytes) { "Local embedding model download ended before all bytes were received" }
            }
            true
        }

    private fun percent(downloadedBytes: Long, expectedBytes: Long?): Int? =
        expectedBytes?.takeIf { it > 0L }?.let { ((downloadedBytes * 100L) / it).coerceIn(0L, 100L).toInt() }

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
    }
}
