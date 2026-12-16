package com.cbgm.sparrow.feature.voice.domain.usecase

import com.cbgm.sparrow.feature.voice.domain.repository.VoiceMessageRepository

class LoadVoiceMessageAudioUseCase(
    private val repository: VoiceMessageRepository
) {
    suspend operator fun invoke(localFilePath: String): Result<ByteArray> = repository.loadAudio(localFilePath)
}
