package com.cbgm.sparrow.feature.voice.domain.usecase

import com.cbgm.sparrow.feature.voice.domain.model.VoiceTranscript
import com.cbgm.sparrow.feature.voice.domain.repository.VoiceMessageRepository

class SaveVoiceMessageTranscriptUseCase(
    private val repository: VoiceMessageRepository
) {
    suspend operator fun invoke(partId: String, transcript: VoiceTranscript): Result<Unit> =
        repository.saveTranscript(partId, transcript)
}
