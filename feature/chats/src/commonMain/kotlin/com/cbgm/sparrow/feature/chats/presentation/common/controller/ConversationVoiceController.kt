package com.cbgm.sparrow.feature.chats.presentation.common.controller

import com.cbgm.sparrow.core.base.messagepart.domain.model.Voice
import com.cbgm.sparrow.feature.voice.domain.usecase.GetRecordedVoiceAttachmentUseCase
import com.cbgm.sparrow.feature.voice.domain.usecase.ResetVoiceComposerUseCase

class ConversationVoiceController(
    private val getRecordedVoiceAttachment: GetRecordedVoiceAttachmentUseCase,
    private val resetVoiceComposer: ResetVoiceComposerUseCase,
    private val media: ConversationMediaController
) {
    suspend fun recordedPart(): Result<Voice> = getRecordedVoiceAttachment()

    /** The recording leaves the composer as soon as it is sent; its file stays until [deleteSent]. */
    fun clearComposer() {
        resetVoiceComposer()
    }

    /** Deletes the sent recording's file once sending is over. */
    fun deleteSent(parts: List<com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart>) {
        parts.mapNotNull { it as? Voice }.singleOrNull()?.localFilePath?.let {
            media.deleteLocalPaths(
                listOf(it)
            )
        }
    }
}
