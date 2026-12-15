package com.cbgm.sparrow.feature.voice.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.EncryptedBlobReference
import com.cbgm.sparrow.feature.voice.domain.repository.VoiceRepository

class ToggleVoiceMessagePlaybackUseCase(
    private val loadVoiceMessageAudio: LoadVoiceMessageAudioUseCase,
    private val repository: VoiceRepository
) {
    suspend operator fun invoke(
        partId: String,
        durationMilliseconds: Long,
        pinnedBlob: EncryptedBlobReference? = null
    ): Result<Unit> =
        loadVoiceMessageAudio(partId, pinnedBlob)
            .mapCatching { bytes ->
                repository.toggleMessagePlayback(
                    attachmentId = partId,
                    bytes = bytes,
                    durationMilliseconds = durationMilliseconds
                ).getOrThrow()
            }
}
