package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.core.util.coroutines.ApplicationCoroutineScope
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.feature.attachments.domain.repository.AttachmentBlobRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Starts downloading a received message's attachments in the background (best effort, deduplicated). */
class CacheIncomingAttachmentsUseCase(
    private val repository: AttachmentBlobRepository,
    private val downloadAttachment: DownloadAttachmentUseCase,
    private val applicationScope: ApplicationCoroutineScope
) {
    private val logger = SparrowLog.withTag("CacheIncomingAttachments")

    operator fun invoke(messageId: String): Result<Unit> =
        safeCall {
            applicationScope.launch { cache(messageId) }
            Unit
        }

    private suspend fun cache(messageId: String) {
        if (!repository.startCaching(messageId).getOrDefault(false)) return
        try {
            val partIds = repository.blobPartIds(messageId).getOrDefault(emptyList())
            coroutineScope {
                partIds
                    .map { partId ->
                        async {
                            downloadAttachment(partId).onFailure { error ->
                                logger.error(error) { "Could not cache message part $partId" }
                            }
                        }
                    }.awaitAll()
            }
        } finally {
            withContext(NonCancellable) { repository.finishCaching(messageId) }
        }
    }
}
