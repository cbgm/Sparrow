package com.cbgm.sparrow.feature.voice.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.EncryptedBlobReference
import com.cbgm.sparrow.feature.voice.domain.repository.VoiceMessageRepository

class LoadVoiceMessageAudioUseCase(
    private val repository: VoiceMessageRepository
) {
    suspend operator fun invoke(partId: String, pinnedBlob: EncryptedBlobReference? = null): Result<ByteArray> =
        repository.loadAudio(partId, pinnedBlob)
}
