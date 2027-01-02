package com.cbgm.sparrow.feature.chats.presentation.common.controller

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessageAttachmentPolicy
import com.cbgm.sparrow.core.util.coroutines.ApplicationCoroutineScope
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.feature.media.domain.usecase.DeleteMediaSelectionFileUseCase
import com.cbgm.sparrow.feature.media.presentation.model.FileMediaSelectionUi
import com.cbgm.sparrow.feature.media.presentation.model.MediaSelectionUi
import com.cbgm.sparrow.feature.media.presentation.model.MediaTypeUi
import com.cbgm.sparrow.feature.media.presentation.model.VisualMediaSelectionUi
import com.cbgm.sparrow.feature.media.presentation.model.localFilePaths
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ConversationMediaController(
    private val deleteMediaSelectionFile: DeleteMediaSelectionFileUseCase,
    private val applicationScope: ApplicationCoroutineScope
) {
    private val _selected = MutableStateFlow<List<MediaSelectionUi>>(emptyList())
    val selected: StateFlow<List<MediaSelectionUi>> = _selected.asStateFlow()

    private val logger = SparrowLog.withTag("ConversationMediaController")

    fun select(media: List<MediaSelectionUi>): Result<Unit> = safeCall(logFailure = false) {
        validate(media)
    }.onSuccess {
        val removed = selected.value.filterNot { old -> media.any { it.id == old.id } }
        _selected.value = media
        deleteLocalCopies(removed)
    }.onFailure {
        val accepted = selected.value.mapTo(mutableSetOf(), MediaSelectionUi::id)
        deleteLocalCopies(media.filterNot { it.id in accepted })
    }

    /** Puts back attachments that are already stored (a draft); copies no longer selected are deleted. */
    fun restore(media: List<MediaSelectionUi>) {
        val removed = selected.value.filterNot { old -> media.any { it.id == old.id } }
        _selected.value = media
        deleteLocalCopies(removed)
    }

    /** Empties the selection but keeps the files: a message being sent still needs them. */
    fun releaseSelection(): List<MediaSelectionUi> = selected.value.also { _selected.value = emptyList() }

    fun deleteLocalCopies(media: List<MediaSelectionUi>) {
        if (media.isEmpty()) return
        applicationScope.launch {
            for (item in media) {
                for (path in item.localFilePaths) {
                    deleteMediaSelectionFile(path)
                        .onFailure { logger.error(it) { "Could not clean up pending media" } }
                }
            }
        }
    }

    fun deleteLocalPaths(paths: List<String>) {
        if (paths.isEmpty()) return
        applicationScope.launch {
            for (path in paths.distinct()) {
                deleteMediaSelectionFile(path)
                    .onFailure { logger.error(it) { "Could not clean up attachment media" } }
            }
        }
    }

    private fun validate(media: List<MediaSelectionUi>) {
        require(media.size <= MessageAttachmentPolicy.MAX_ATTACHMENTS_PER_MESSAGE) { "Too many attachments selected" }
        require(
            media.map(MediaSelectionUi::id).distinct().size == media.size
        ) { "Attachment IDs must be unique" }
        require(media.sumOf(MediaSelectionUi::byteSize) <= MessageAttachmentPolicy.MAX_TOTAL_ATTACHMENT_BYTES) {
            "Selected attachments exceed the total attachment size limit"
        }
        for (item in media) {
            require(item.byteSize > 0L) { "Selected attachment is empty" }
            when (item) {
                is VisualMediaSelectionUi -> when (item.type) {
                    MediaTypeUi.IMAGE -> {
                        require(item.byteSize <= MessageAttachmentPolicy.MAX_IMAGE_BYTES) { "Image attachment too large" }
                        require(item.mimeType.startsWith("image/") && item.width != null && item.height != null) {
                            "Invalid image attachment"
                        }
                    }

                    MediaTypeUi.VIDEO -> require(
                        item.byteSize <= MessageAttachmentPolicy.MAX_VIDEO_BYTES && item.mimeType.startsWith(
                            "video/"
                        )
                    ) { "Invalid video attachment" }
                }

                is FileMediaSelectionUi -> require(
                    item.byteSize <= MessageAttachmentPolicy.MAX_FILE_BYTES && item.fileName.isNotBlank()
                ) { "Invalid file attachment" }
            }
        }
    }
}
