package com.cbgm.sparrow.feature.voice.domain.usecase

import com.cbgm.sparrow.feature.voice.domain.repository.VoiceMessageRepository

class LoadVoiceMessageAudioUseCase(
    private val repository: VoiceMessageRepository
) {
    suspend operator fun invoke(partId: String, groupId: String? = null): Result<ByteArray> =
        repository.loadAudio(partId, groupId)
}
