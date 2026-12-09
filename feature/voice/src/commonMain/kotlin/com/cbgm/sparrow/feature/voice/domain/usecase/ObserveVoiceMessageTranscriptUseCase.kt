package com.cbgm.sparrow.feature.voice.domain.usecase

import com.cbgm.sparrow.feature.voice.domain.model.VoiceTranscript
import com.cbgm.sparrow.feature.voice.domain.repository.VoiceMessageRepository
import kotlinx.coroutines.flow.Flow

class ObserveVoiceMessageTranscriptUseCase(
    private val repository: VoiceMessageRepository
) {
    operator fun invoke(partId: String): Flow<VoiceTranscript?> = repository.observeTranscript(partId)
}
