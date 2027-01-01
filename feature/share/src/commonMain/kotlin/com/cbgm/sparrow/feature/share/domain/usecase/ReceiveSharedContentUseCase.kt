package com.cbgm.sparrow.feature.share.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessageAttachmentPolicy
import com.cbgm.sparrow.core.util.id.IdGenerator
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.media.domain.model.GalleryPickerConfig
import com.cbgm.sparrow.feature.media.domain.model.MediaSelection
import com.cbgm.sparrow.feature.media.domain.model.localFilePaths
import com.cbgm.sparrow.feature.media.domain.usecase.DeleteMediaSelectionFilesUseCase
import com.cbgm.sparrow.feature.media.domain.usecase.PrepareMediaSelectionUseCase
import com.cbgm.sparrow.feature.media.domain.usecase.ReadGalleryMediaUseCase
import com.cbgm.sparrow.feature.media.domain.usecase.ReadPickedFileUseCase
import com.cbgm.sparrow.feature.share.domain.model.PendingShare
import com.cbgm.sparrow.feature.share.domain.model.SharedContent
import com.cbgm.sparrow.feature.share.domain.model.SharedItem
import com.cbgm.sparrow.feature.share.domain.repository.PendingShareRepository

/**
 * Starts the waiting share at once, so "Send to" opens without delay, then copies the shared items into private
 * composer copies one by one, within the attachment limits, while the app may still read them. Photos and videos are
 * prepared like gallery picks, everything else as files. A share still waiting is replaced. Fails when nothing at all
 * could be added.
 */
class ReceiveSharedContentUseCase(
    private val pendingShares: PendingShareRepository,
    private val readGalleryMedia: ReadGalleryMediaUseCase,
    private val readPickedFile: ReadPickedFileUseCase,
    private val prepareMediaSelection: PrepareMediaSelectionUseCase,
    private val deleteMediaSelectionFiles: DeleteMediaSelectionFilesUseCase
) {
    suspend operator fun invoke(
        text: String,
        items: List<SharedItem>
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val trimmedText = text.trim()
            val accepted = items.distinctBy(SharedItem::reference).take(MessageAttachmentPolicy.MAX_ATTACHMENTS_PER_MESSAGE)
            check(trimmedText.isNotEmpty() || accepted.isNotEmpty()) { NOTHING_ADDED }

            val shareId = IdGenerator.generate(prefix = "share")
            val replaced =
                pendingShares.start(
                    PendingShare(
                        id = shareId,
                        content = SharedContent(text = trimmedText, media = emptyList(), skippedCount = items.size - accepted.size),
                        remainingCount = accepted.size
                    )
                )
            replaced?.let { previous -> deleteMediaSelectionFiles(previous.media.flatMap { it.localFilePaths }) }

            var totalBytes = 0L
            var firstFailure: Throwable? = null
            for (item in accepted) {
                val selection =
                    prepare(item)
                        .onFailure { error ->
                            logger.warn(error) { "Shared item not added" }
                            if (firstFailure == null) firstFailure = error
                        }.getOrNull()
                val added = selection?.takeIf { totalBytes + it.byteSize <= MessageAttachmentPolicy.MAX_TOTAL_ATTACHMENT_BYTES }
                if (added != null) totalBytes += added.byteSize
                val stillWaiting =
                    pendingShares.update(shareId) { share ->
                        val content =
                            if (added != null) {
                                share.content.copy(media = share.content.media + added)
                            } else {
                                share.content.copy(skippedCount = share.content.skippedCount + 1)
                            }
                        share.copy(content = content, remainingCount = share.remainingCount - 1)
                    }
                if (selection != null && (added == null || !stillWaiting)) deleteMediaSelectionFiles(selection.localFilePaths)
                // Closed or replaced meanwhile: the rest is not needed any more.
                if (!stillWaiting) return@safeSuspendCall
            }

            val finished = pendingShares.pending.value?.takeIf { share -> share.id == shareId } ?: return@safeSuspendCall
            if (finished.content.text.isEmpty() && finished.content.media.isEmpty()) {
                pendingShares.remove(shareId)
                // With why the items failed, for the error log.
                throw IllegalStateException(NOTHING_ADDED, firstFailure)
            }
        }

    private suspend fun prepare(item: SharedItem): Result<MediaSelection> =
        safeSuspendCall(logFailure = false) {
            if (item.mimeType.startsWith("image/") || item.mimeType.startsWith("video/")) {
                val media = readGalleryMedia(item.reference, GALLERY_CONFIG).getOrThrow()
                prepareMediaSelection.fromGalleryMedia(media).getOrThrow()
            } else {
                val file = readPickedFile(item.reference, MessageAttachmentPolicy.MAX_FILE_BYTES).getOrThrow()
                prepareMediaSelection.fromPickedFile(file).getOrThrow()
            }
        }

    private companion object {
        const val NOTHING_ADDED = "Nothing that was shared could be added"

        val logger = SparrowLog.withTag("ReceiveSharedContent")

        val GALLERY_CONFIG =
            GalleryPickerConfig(
                maxItems = MessageAttachmentPolicy.MAX_ATTACHMENTS_PER_MESSAGE,
                maxImageDimension = MessageAttachmentPolicy.MAX_IMAGE_DIMENSION,
                maxImageBytes = MessageAttachmentPolicy.MAX_IMAGE_BYTES,
                maxVideoBytes = MessageAttachmentPolicy.MAX_VIDEO_BYTES
            )
    }
}
