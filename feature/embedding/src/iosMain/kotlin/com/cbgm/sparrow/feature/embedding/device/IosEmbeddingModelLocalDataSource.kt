package com.cbgm.sparrow.feature.embedding.device

import com.cbgm.sparrow.feature.embedding.data.datasource.EmbeddingModelLocalDataSource
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The on-device embedding model on iOS: downloaded on request and checked against its pinned SHA-256. */
internal class IosEmbeddingModelLocalDataSource(
    private val modelFiles: IosLocalEmbeddingModelFiles,
    private val downloader: IosLocalEmbeddingModelDownloader
) : EmbeddingModelLocalDataSource {
    private val downloadMutex = Mutex()

    override suspend fun isModelReady(): Boolean = modelFiles.isModelReady()

    override suspend fun downloadAndVerify(onProgress: (Float?) -> Unit) {
        downloadMutex.withLock {
            if (modelFiles.isModelReady()) {
                onProgress(1f)
                return
            }
            downloader.downloadAndVerify { progress -> onProgress(progress) }
        }
    }

    override suspend fun deleteModel() {
        downloadMutex.withLock { modelFiles.deleteAll() }
    }
}
